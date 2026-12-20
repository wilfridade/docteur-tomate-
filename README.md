# Docteur Tomate

Application Android gratuite qui reconnaît les maladies de la tomate à partir d'une photo de feuille, **sans internet**, et donne le traitement (naturel et chimique) et la prévention, en français.

## Télécharger l'application

Allez dans **Releases → « Docteur Tomate - application Android »** et téléchargez `DocteurTomate.apk`. Sur le téléphone, autorisez l'installation depuis des sources inconnues, puis ouvrez le fichier.

## Maladies reconnues

Gale bactérienne, alternariose, mildiou, cladosporiose, septoriose, acariens, corynesporiose, virus de l'enroulement jaune (TYLCV), virus de la mosaïque, et plante saine. Le guide intégré décrit aussi le flétrissement bactérien, le cul noir, Tuta absoluta, les nématodes et la mouche blanche.

## Comment c'est fabriqué

1. **Entraîner le modèle** (onglet Actions → « Entrainer le modele » → Run workflow) : télécharge les photos publiques PlantVillage, entraîne un MobileNetV2 et le convertit en TensorFlow Lite. Le résultat est mis dans la release `modele`.
2. **Fabriquer l'apk** : se lance tout seul après l'entraînement et à chaque modification du code. L'apk est mis dans la release `apk`.

## Améliorer la précision avec des photos du Bénin

Ajoutez des photos prises au champ dans un dossier `photos/`, avec un sous-dossier par maladie portant exactement le même nom que dans `labels.txt` (par exemple `photos/Tomato___Late_blight/`), puis relancez l'entraînement.

## Contenu

- `app/` : application Android (Kotlin)
- `app/src/main/assets/fiches.json` : fiches de diagnostic et de traitement
- `app/src/main/assets/guide.json` : guide des autres problèmes
- `training/train.py` : entraînement du modèle

Le diagnostic par photo est une aide : en cas de doute, consultez un agent de vulgarisation agricole.
