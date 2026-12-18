# Architecture models

PlantUML sources are self-contained (no remote includes). Rendered SVGs are included
for direct viewing. C4 models use explicit C4 level/type labels and plain PlantUML
elements rather than an externally downloaded C4 macro library.

| Model | Source | Image |
|---|---|---|
| C4 Level 1: context | [source](c4-context.puml) | [SVG](c4-context.svg) |
| C4 Level 2: containers | [source](c4-containers.puml) | [SVG](c4-containers.svg) |
| C4 Level 3: game components | [source](c4-game-components.puml) | [SVG](c4-game-components.svg) |
| UML sequence | [source](game-sequence.puml) | [SVG](game-sequence.svg) |
| UML state machine | [source](game-state.puml) | [SVG](game-state.svg) |
| UML deployment | [source](deployment.puml) | [SVG](deployment.svg) |

With PlantUML 1.2025.10 and Java installed, regenerate without Graphviz:

```sh
java -jar plantuml.jar -checkonly docs/diagrams/*.puml
java -jar plantuml.jar -Playout=smetana -tsvg docs/diagrams/*.puml
```
