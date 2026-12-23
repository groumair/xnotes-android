# Règles de développement — BetterXNote (`xnotes-android` fork)

Ce dépôt est un fork personnel de `xnotes-android` destiné à recevoir régulièrement des mises à jour depuis le dépôt d'origine (`upstream`).
La priorité absolue est de **minimiser les conflits Git** lors des futurs `merge` ou `rebase`, et de garder le code propre et modulaire.

## Architecture et isolation du code
1. **Package dédié obligatoire :** Toute nouvelle logique métier, état, composant UI (Jetpack Compose), helper ou constante doit être créé dans un package dédié : `app/src/main/java/com/xnotes/custom/` (avec des sous-packages par fonctionnalité si besoin, ex. `custom/ephemeralpen/`, `custom/scratchpad/`, `custom/layers/`, etc.).
2. **Ressources isolées :** Ne jamais modifier `values/strings.xml` ni `values-b+zh+Hans/strings.xml`. Tous les nouveaux textes et chaînes de caractères doivent être ajoutés dans `app/src/main/res/values/strings_custom.xml`.
3. **Modifications minimales dans les fichiers d'origine :** Si une fonctionnalité doit s'intégrer à un écran, une barre d'outils ou un ViewModel existant, l'unique modification autorisée dans le fichier d'origine est un **appel minimal (1 à 3 lignes)** vers une fonction/composable défini dans `com.xnotes.custom`.
4. **Ne pas reformater le code existant :** Ne jamais modifier l'indentation, l'ordre des imports, les commentaires ou les lignes voisines non concernées dans les fichiers d'origine.

## Méthode de travail
1. **Plan avant exécution :** Avant toute implémentation touchant un fichier existant, proposer un plan précis listant :
   - Les nouveaux fichiers à créer dans `custom/`
   - Les lignes exactes qui seront ajoutées dans les fichiers d'origine
2. **Une tâche à la fois :** N'implémenter qu'une seule fonctionnalité de `SPEC.md` par session, sans anticiper ni modifier les autres.
3. **Préserver la configuration locale :** Ne pas modifier `applicationId` (`com.xnotes.dev`) dans `app/build.gradle.kts` ni les réglages Gradle locaux sans demande explicite.