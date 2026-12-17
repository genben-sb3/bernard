# Nether mit Bauraum bis y 511

Überschreibt `minecraft:the_nether`: `height` 256 → 512. Unten bleibt alles wie im normalen Nether (Bedrock-Dach bei
y 127, `logical_height` 128, Portale verhalten sich wie immer); über dem Dach ist Platz bis y 511 für die Zitadelle.
Installieren: nach `<welt>/datapacks/` kopieren, Server neu starten. Vorher die Nether-Regionen sichern.

Dazu das Biom `bernard:kastell` (per `/fillbiome` nur über die Zitadelle gelegt): Schneeflocken in der Luft, Wasser
verdampft nicht, Schneegolems schmelzen nicht, hellerer Nebel, Musik der gefrorenen Gipfel, keine Mobs.

Außerdem die fünf Nether-Biome ohne Gold-, Quarz- und Netherit-Erz: Lonedge kontrolliert alle Ressourcen. Bereits
erzeugte Chunks säubert das Plugin (`NetherReich`) beim ersten Laden.
