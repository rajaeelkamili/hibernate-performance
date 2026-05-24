# TP 7 – Cache L2, N+1, JOIN FETCH & Entity Graphs

## Objectifs

1. Activer le **cache de second niveau** Hibernate (Ehcache)
2. Mesurer les performances **avant / après** le cache
3. Identifier et corriger le problème **N+1**
4. Utiliser **JOIN FETCH** et les **Entity Graphs**

## Structure

```
hibernate-performance/
├── pom.xml
└── src/main/
    ├── java/com/example/
    │   ├── model/
    │   │   ├── Auteur.java       ← @Cacheable + @OneToMany
    │   │   ├── Livre.java        ← @Cacheable + @NamedEntityGraph
    │   │   └── Categorie.java    ← @Cacheable + @ManyToMany
    │   ├── service/
    │   │   ├── DataInitService.java
    │   │   └── PerformanceTestService.java   ← 5 tests
    │   └── App.java              ← main()
    └── resources/
        ├── META-INF/persistence.xml   ← Ehcache activé + statistiques
        └── ehcache.xml                ← TTL / taille des régions
```

## Lancement

```bash
mvn clean compile exec:java
```

Ou depuis votre IDE : exécuter `com.example.App`.

## Tests inclus

| # | Méthode | Ce qu'on observe |
|---|---------|-----------------|
| 1 | `testN1Problem()` | Explosion du nombre de requêtes SQL (1 + N + N×M) |
| 2 | `testJoinFetch()` | Réduction des requêtes grâce au `JOIN FETCH` |
| 3 | `testEntityGraph()` | Chargement ciblé via `@NamedEntityGraph` |
| 4 | `testSecondLevelCache()` | Miss → Hit sur le cache L2 entre deux `EntityManager` |
| 5 | `testPerformanceComparison()` | Gain de temps mesurable sur 100 itérations |

## Points clés à noter dans la console

- **Nombre de requêtes SQL** entre le test 1 et les tests 2/3
- **Hits / Miss** du cache L2 entre le 1er et le 2ème accès (test 4)
- **Différence de temps (ms)** avec et sans cache (test 5)
