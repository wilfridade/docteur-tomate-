"""Entraîne le modèle Docteur Tomate (MobileNetV2) et l'exporte en TensorFlow Lite.

Usage :
  python training/train.py --data chemin/vers/dossiers_classes --out sortie/

Le dossier --data contient un sous-dossier par classe (ex. Tomato___Late_blight/).
Sortie : model.tflite, labels.txt, metrics.json
"""
import argparse
import json
import os
import random
import shutil

import numpy as np
import tensorflow as tf

IMG = 224
AUTOTUNE = tf.data.AUTOTUNE
EXT = (".jpg", ".jpeg", ".png", ".JPG", ".JPEG", ".PNG")


def make_subset(src, dst, per_class, seed, autre_max):
    """Copie au plus per_class images par classe dans dst (équilibre les classes)."""
    rng = random.Random(seed)
    if os.path.exists(dst):
        shutil.rmtree(dst)
    classes = sorted(d for d in os.listdir(src) if os.path.isdir(os.path.join(src, d)))
    for c in classes:
        files = sorted(f for f in os.listdir(os.path.join(src, c)) if f.endswith(EXT))
        rng.shuffle(files)
        n = autre_max if c == "Autre" else per_class
        os.makedirs(os.path.join(dst, c))
        for f in files[:n]:
            shutil.copy(os.path.join(src, c, f), os.path.join(dst, c, f))
        print(f"{c}: {min(len(files), n)} images (sur {len(files)})")
    return classes


def augment(x, y):
    """Variations pour imiter des photos prises au champ (lumière, cadrage, angle)."""
    x = tf.image.random_flip_left_right(x)
    x = tf.image.random_flip_up_down(x)
    x = tf.image.rot90(x, tf.random.uniform([], 0, 4, dtype=tf.int32))
    scale = tf.random.uniform([], 0.75, 1.0)
    size = tf.cast(scale * IMG, tf.int32)
    x = tf.image.random_crop(x, tf.stack([tf.shape(x)[0], size, size, 3]))
    x = tf.image.resize(x, [IMG, IMG])
    x = tf.image.random_brightness(x, 40.0)
    x = tf.image.random_contrast(x, 0.7, 1.3)
    x = tf.image.random_saturation(x, 0.7, 1.3)
    x = tf.image.random_hue(x, 0.04)
    x = tf.clip_by_value(x, 0.0, 255.0)
    return x, y


def build(n_classes, weights):
    inp = tf.keras.Input((IMG, IMG, 3), name="image")  # pixels RGB 0..255
    x = tf.keras.layers.Rescaling(1.0 / 127.5, offset=-1.0)(inp)
    base = tf.keras.applications.MobileNetV2(
        input_shape=(IMG, IMG, 3), include_top=False, weights=weights, pooling="avg"
    )
    base.trainable = False
    x = base(x, training=False)
    x = tf.keras.layers.Dropout(0.3)(x)
    out = tf.keras.layers.Dense(n_classes, activation="softmax", name="probas")(x)
    return tf.keras.Model(inp, out), base


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--data", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--per-class", type=int, default=700)
    ap.add_argument("--autre-max", type=int, default=2400, help="images max pour la classe Autre")
    ap.add_argument("--epochs", type=int, default=8)
    ap.add_argument("--fine-epochs", type=int, default=8)
    ap.add_argument("--weights", default="imagenet", help="imagenet, ou none pour un test")
    ap.add_argument("--seed", type=int, default=42)
    a = ap.parse_args()

    os.makedirs(a.out, exist_ok=True)
    subset = os.path.join(a.out, "_subset")
    classes = make_subset(a.data, subset, a.per_class, a.seed, a.autre_max)

    kw = dict(image_size=(IMG, IMG), batch_size=32, seed=a.seed, validation_split=0.15,
              label_mode="int", class_names=classes)
    train = tf.keras.utils.image_dataset_from_directory(subset, subset="training", **kw)
    val = tf.keras.utils.image_dataset_from_directory(subset, subset="validation", **kw)
    train = train.map(augment, num_parallel_calls=AUTOTUNE).prefetch(AUTOTUNE)
    val = val.cache().prefetch(AUTOTUNE)

    weights = None if a.weights == "none" else a.weights
    model, base = build(len(classes), weights)

    model.compile(optimizer=tf.keras.optimizers.Adam(1e-3), loss="sparse_categorical_crossentropy", metrics=["accuracy"])
    model.fit(train, validation_data=val, epochs=a.epochs)

    if a.fine_epochs > 0:
        base.trainable = True
        for layer in base.layers[:-30]:
            layer.trainable = False
        model.compile(optimizer=tf.keras.optimizers.Adam(5e-5), loss="sparse_categorical_crossentropy", metrics=["accuracy"])
        model.fit(train, validation_data=val, epochs=a.fine_epochs)

    # Évaluation par classe
    y_true, y_pred = [], []
    for x, y in val:
        y_true += list(y.numpy())
        y_pred += list(np.argmax(model.predict(x, verbose=0), axis=1))
    y_true, y_pred = np.array(y_true), np.array(y_pred)
    per_class = {c: float(np.mean(y_pred[y_true == i] == i)) if np.any(y_true == i) else None
                 for i, c in enumerate(classes)}
    metrics = {"val_accuracy": float(np.mean(y_true == y_pred)), "par_classe": per_class,
               "images_validation": int(len(y_true))}
    print(json.dumps(metrics, indent=2, ensure_ascii=False))

    # Sauvegarde, puis conversion via SavedModel (contourne un bug de from_keras_model avec Keras 3)
    model.save(os.path.join(a.out, "model.keras"))
    saved = os.path.join(a.out, "_saved")
    model.export(saved)
    conv = tf.lite.TFLiteConverter.from_saved_model(saved)
    conv.optimizations = [tf.lite.Optimize.DEFAULT]
    tfl = conv.convert()
    with open(os.path.join(a.out, "model.tflite"), "wb") as f:
        f.write(tfl)
    with open(os.path.join(a.out, "labels.txt"), "w", encoding="utf-8") as f:
        f.write("\n".join(classes) + "\n")
    with open(os.path.join(a.out, "metrics.json"), "w", encoding="utf-8") as f:
        json.dump(metrics, f, indent=2, ensure_ascii=False)

    # Vérifie que le modèle TFLite tourne et donne le même résultat que Keras
    it = tf.lite.Interpreter(model_content=tfl)
    it.allocate_tensors()
    x, _ = next(iter(val))
    sample = x[:1].numpy().astype(np.float32)
    it.set_tensor(it.get_input_details()[0]["index"], sample)
    it.invoke()
    p_lite = it.get_tensor(it.get_output_details()[0]["index"])[0]
    p_keras = model.predict(sample, verbose=0)[0]
    print("TFLite OK, entrée", it.get_input_details()[0]["shape"], "sortie", p_lite.shape,
          "même classe que Keras :", int(np.argmax(p_lite)) == int(np.argmax(p_keras)))
    print(f"Taille du modèle : {len(tfl) / 1e6:.1f} Mo")
    shutil.rmtree(subset)
    shutil.rmtree(saved)


if __name__ == "__main__":
    main()
