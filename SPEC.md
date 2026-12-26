# Cahier des charges — BetterXNote

Liste des fonctionnalités personnalisées à implémenter dans l'ordre recommandé (du plus simple au plus complexe), en respectant strictement les règles d'isolation définies dans `AGENTS.md`.

---

## 1. Stylo éphémère (brouillon direct sur la page)
- **Objectif :** Permettre de griffonner temporairement directement sur la page en cours sans polluer la note.
- **Comportement :**
  - Nouvel outil de stylo éphémère dans la barre d'outils.
  - Tant qu'il est sélectionné, l'utilisateur peut écrire/dessiner librement sur un calque temporaire en mémoire (RAM uniquement, jamais persisté dans le document).
  - Dès que l'outil est désélectionné (ou qu'un autre outil est choisi), tous les traits tracés avec le stylo éphémère sont effacés instantanément.
- **Contraintes techniques :** Ne pas modifier le format de fichier ni la base de données.

## 2. Panneau de brouillon rapide (overlay)
- **Objectif :** Disposer d'une petite ardoise de brouillon accessible à tout moment par-dessus le document.
- **Comportement :**
  - Un bouton discret flottant sur le côté de l'écran ouvre un panneau/feuille vierge par-dessus la page active.
  - L'utilisateur peut écrire, calculer ou schématiser dessus.
  - À la fermeture du panneau, son contenu est automatiquement supprimé.
- **Note technique :** Réutiliser si possible le moteur de tracé en mémoire développé pour le stylo éphémère (fonctionnalité 1).

## 3. Stylo / calque masquable (révision & correction)
- **Objectif :** Écrire des annotations ou corrections sur un calque séparé que l'on peut afficher ou masquer à la demande.
- **Comportement :**
  - Outil stylo dédié qui enregistre les traits sur un calque logique distinct, **sauvegardé avec le document**.
  - Un bouton dédié dans l'interface permet de basculer la visibilité (afficher / masquer) de ce calque à tout moment.

## 4. Mise en page automatique avec pied de page
- **Objectif :** Structurer proprement la page en réservant automatiquement une bande en bas.
- **Comportement :**
  - Action/option permettant de délimiter la zone d'écriture principale au-dessus d'un pied de page.
  - Le pied de page affiche automatiquement le titre du document, la date de création, ou une information libre saisie par l'utilisateur au moment de l'activation.

## 5. Tableaux à cases personnalisables
- **Objectif :** Insérer et manipuler des tableaux/grilles flexibles dans les pages.
- **Comportement :**
  - Choix libre du nombre de cases (lignes/colonnes régulières ou disposition personnalisée).
  - Possibilité de redimensionner, réorganiser et ajuster les cases après insertion.
  - Possibilité d'écrire à l'intérieur des cases.

## 6. Liens inter-pages & intégration d'extraits PDF / images
- **Partie A — Liens entre documents / pages :**
  - Insérer un lien cliquable dans une page pointant vers un autre document à un numéro de page précis.
  - Le clic ouvre directement le document cible à la page indiquée.
- **Partie B — Extraits de PDF / images :**
  - Depuis un PDF ou une image déjà importé dans l'application, sélectionner/recadrer une zone précise et l'intégrer directement dans la page active.

  ## 7. Système d'onglets multi-documents
- Permettre d'ouvrir plusieurs fichiers (notes et PDF) simultanément dans l'éditeur.
- Afficher une barre d'onglets en haut de l'écran listant les documents ouverts, permettant de passer de l'un à l'autre en un clic et de fermer un onglet.
- Ajouter une option permettant d'afficher ou de masquer la barre d'onglets.

## 8. Mémoire de couleur par outil et par document
- Associer une couleur mémorisée à chaque outil indépendamment : lorsqu'on sélectionne un outil, la couleur active devient automatiquement la dernière couleur utilisée avec cet outil.
- Cette association est propre à chaque document (elle n'est pas globale) : chaque note ou PDF conserve ses propres dernières couleurs par outil, sauvegardées à la fermeture et restaurées à la réouverture.

## 9. Refonte visuelle et coloration des dossiers sur l'écran d'accueil
- Moderniser l'apparence des dossiers dans l'explorateur de l'écran d'accueil pour se rapprocher fortement (ou reproduire) du design des dossiers de Samsung Notes *(image de référence jointe)*.
- Permettre à l'utilisateur d'attribuer une couleur personnalisée à chaque dossier pour faciliter leur identification visuelle.

## 10. Style de note par défaut et palette de couleurs par document
- Ajouter dans les paramètres de l'application une section « Style de note par défaut » appliquée automatiquement à toute nouvelle note créée.
- Ce style par défaut inclut :
  - les marges,
  - le pied de page (activation et contenu des zones gauche/droite),
  - le modèle de page (template),
  - la couleur de la page,
  - la liste des couleurs rapides affichée en haut de la page.
- Associer la liste des couleurs rapides affichée en haut de la page à chaque document individuellement (enregistrée et restaurée avec la note).