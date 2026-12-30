# Tests de Retrofutur

Trois niveaux, lancés par un seul script :

| Niveau | Où | Contenu |
|---|---|---|
| Unitaire | `app/src/test/…` | Logique pure : journée et jauge, jumelage, GTFS, destinations de bus, alertes. JVM seule. |
| Fonctionnel | `app/src/test/…/lifequest`, `ui`, `lockscreen`, `suzette` | Robolectric (JVM, sans téléphone) : client LifeQuest contre un faux serveur, ViewModel, écrans Compose, fond de veille. `CapturesTest` et `LockWallpaperTest` enregistrent des images dans `app/build/captures/`, à regarder. |
| Acceptation | [ACCEPTATION.md](ACCEPTATION.md) | Un scénario `A-xx` par exigence `R-xx` ([CAHIER_DES_CHARGES.md](../CAHIER_DES_CHARGES.md)) : automatisé quand le test porte l'identifiant, sinon manuel sur le téléphone. |

## Lancer

```bash
scripts/tests.sh           # tests JVM, résumé, liste des scénarios manuels
scripts/tests.sh --build   # + assembleDebug
```

Jamais `connectedAndroidTest` / `connectedCheck` : Gradle désinstallerait l'app du téléphone et effacerait ses données.

## Règle

Après toute nouvelle demande : mettre à jour CAHIER_DES_CHARGES.md, ACCEPTATION.md et les tests **dans le même commit** que le code.
Tout bug corrigé reçoit un test de non-régression. Un test qui échoue n'est jamais affaibli pour passer.
Le test `TransportGtfsTest#realFeeds` ne s'exécute que si les vrais fichiers GTFS sont fournis.
