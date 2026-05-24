package com.example.service;

import com.example.model.Auteur;
import com.example.model.Livre;
import org.hibernate.Session;
import org.hibernate.stat.Statistics;

import javax.persistence.*;
import java.util.List;

public class PerformanceTestService {

    private final EntityManagerFactory emf;

    public PerformanceTestService(EntityManagerFactory emf) {
        this.emf = emf;
    }

    // ─────────────────────────────────────────────────────────────────────
    //  Utilitaires statistiques
    // ─────────────────────────────────────────────────────────────────────

    private Statistics getStats() {
        return emf.unwrap(org.hibernate.SessionFactory.class).getStatistics();
    }

    public void resetStatistics() {
        getStats().clear();
    }

    public void printStatistics(String testName) {
        Statistics stats = getStats();
        long hits   = stats.getSecondLevelCacheHitCount();
        long misses = stats.getSecondLevelCacheMissCount();
        double ratio = (hits + misses) > 0 ? (double) hits / (hits + misses) : 0.0;

        System.out.println("\n=== Statistiques : " + testName + " ===");
        System.out.println("Requêtes SQL exécutées      : " + stats.getQueryExecutionCount());
        System.out.println("Temps max requête (ms)      : " + stats.getQueryExecutionMaxTime());
        System.out.println("Entités chargées            : " + stats.getEntityLoadCount());
        System.out.println("Hits  cache L2              : " + hits);
        System.out.println("Miss  cache L2              : " + misses);
        System.out.printf ("Ratio hit cache L2          : %.2f%%%n", ratio * 100);
    }

    // ─────────────────────────────────────────────────────────────────────
    //  TEST 1 : Problème N+1 sans optimisation
    // ─────────────────────────────────────────────────────────────────────

    public void testN1Problem() {
        resetStatistics();
        long start = System.currentTimeMillis();

        EntityManager em = emf.createEntityManager();
        try {
            // 1 requête pour charger les auteurs
            List<Auteur> auteurs = em.createQuery("SELECT a FROM Auteur a", Auteur.class)
                    .getResultList();

            // N requêtes pour les livres + N*M requêtes pour les catégories
            for (Auteur auteur : auteurs) {
                System.out.println("Auteur : " + auteur.getNom() + " " + auteur.getPrenom());
                System.out.println("  Nombre de livres : " + auteur.getLivres().size());
                for (Livre livre : auteur.getLivres()) {
                    System.out.println("  - " + livre.getTitre() + " (" + livre.getAnneePublication() + ")");
                    System.out.println("    Catégories : " + livre.getCategories().size());
                }
            }
        } finally {
            em.close();
        }

        System.out.println("Temps d'exécution : " + (System.currentTimeMillis() - start) + " ms");
        printStatistics("Problème N+1 sans optimisation");
    }

    // ─────────────────────────────────────────────────────────────────────
    //  TEST 2 : Résolution N+1 avec JOIN FETCH
    // ─────────────────────────────────────────────────────────────────────

    public void testJoinFetch() {
        resetStatistics();
        long start = System.currentTimeMillis();

        EntityManager em = emf.createEntityManager();
        try {
            // Une seule requête charge auteurs + livres
            List<Auteur> auteurs = em.createQuery(
                    "SELECT DISTINCT a FROM Auteur a LEFT JOIN FETCH a.livres", Auteur.class)
                    .getResultList();

            for (Auteur auteur : auteurs) {
                System.out.println("Auteur : " + auteur.getNom() + " " + auteur.getPrenom());
                System.out.println("  Nombre de livres : " + auteur.getLivres().size());
                for (Livre livre : auteur.getLivres()) {
                    System.out.println("  - " + livre.getTitre() + " (" + livre.getAnneePublication() + ")");
                    // Les catégories ne sont pas dans le fetch → requêtes N+1 restantes ici
                    System.out.println("    Catégories : " + livre.getCategories().size());
                }
            }
        } finally {
            em.close();
        }

        System.out.println("Temps d'exécution : " + (System.currentTimeMillis() - start) + " ms");
        printStatistics("Résolution avec JOIN FETCH");
    }

    // ─────────────────────────────────────────────────────────────────────
    //  TEST 3 : Résolution N+1 avec Entity Graph
    // ─────────────────────────────────────────────────────────────────────

    public void testEntityGraph() {
        resetStatistics();
        long start = System.currentTimeMillis();

        EntityManager em = emf.createEntityManager();
        try {
            // Le graph charge auteur + catégories en même temps que le livre
            EntityGraph<?> graph = em.getEntityGraph("graph.Livre.categoriesEtAuteur");

            List<Livre> livres = em.createQuery("SELECT l FROM Livre l", Livre.class)
                    .setHint("javax.persistence.fetchgraph", graph)
                    .getResultList();

            for (Livre livre : livres) {
                System.out.println("Livre : " + livre.getTitre() + " (" + livre.getAnneePublication() + ")");
                System.out.println("  Auteur     : " + livre.getAuteur().getNom() + " " + livre.getAuteur().getPrenom());
                System.out.println("  Catégories : " + livre.getCategories().size());
            }
        } finally {
            em.close();
        }

        System.out.println("Temps d'exécution : " + (System.currentTimeMillis() - start) + " ms");
        printStatistics("Résolution avec Entity Graphs");
    }

    // ─────────────────────────────────────────────────────────────────────
    //  TEST 4 : Cache de second niveau
    // ─────────────────────────────────────────────────────────────────────

    public void testSecondLevelCache() {
        System.out.println("\n=== Test du cache de second niveau ===");

        // --- Premier accès : MISS ---
        resetStatistics();
        System.out.println("\nPremier accès (miss attendu) :");
        EntityManager em1 = emf.createEntityManager();
        try {
            Auteur a = em1.find(Auteur.class, 1L);
            System.out.println("  Auteur : " + a.getNom() + " " + a.getPrenom());
        } finally {
            em1.close();
        }
        printStatistics("1er accès par ID");

        // --- Deuxième accès : HIT ---
        resetStatistics();
        System.out.println("\nDeuxième accès (hit attendu) :");
        EntityManager em2 = emf.createEntityManager();
        try {
            Auteur a = em2.find(Auteur.class, 1L);
            System.out.println("  Auteur : " + a.getNom() + " " + a.getPrenom());
        } finally {
            em2.close();
        }
        printStatistics("2ème accès par ID");

        // --- Requête JPQL cachée, 1er passage ---
        resetStatistics();
        System.out.println("\nRequête JPQL cachée – 1er passage :");
        EntityManager em3 = emf.createEntityManager();
        try {
            List<Auteur> auteurs = em3.createQuery(
                    "SELECT a FROM Auteur a WHERE a.nom = :nom", Auteur.class)
                    .setParameter("nom", "Hugo")
                    .setHint("org.hibernate.cacheable", true)
                    .getResultList();
            auteurs.forEach(a -> System.out.println("  " + a.getNom() + " " + a.getPrenom()));
        } finally {
            em3.close();
        }
        printStatistics("Requête cachée – 1er passage");

        // --- Requête JPQL cachée, 2ème passage ---
        resetStatistics();
        System.out.println("\nRequête JPQL cachée – 2ème passage :");
        EntityManager em4 = emf.createEntityManager();
        try {
            List<Auteur> auteurs = em4.createQuery(
                    "SELECT a FROM Auteur a WHERE a.nom = :nom", Auteur.class)
                    .setParameter("nom", "Hugo")
                    .setHint("org.hibernate.cacheable", true)
                    .getResultList();
            auteurs.forEach(a -> System.out.println("  " + a.getNom() + " " + a.getPrenom()));
        } finally {
            em4.close();
        }
        printStatistics("Requête cachée – 2ème passage");
    }

    // ─────────────────────────────────────────────────────────────────────
    //  TEST 5 : Comparaison performances avec / sans cache
    // ─────────────────────────────────────────────────────────────────────

    public void testPerformanceComparison() {
        System.out.println("\n=== Comparaison des performances avec et sans cache ===");
        final int ITERATIONS = 100;

        // --- Sans cache : on vide toutes les régions avant chaque mesure ---
        emf.unwrap(org.hibernate.SessionFactory.class).getCache().evictAllRegions();

        System.out.println("\nTest SANS cache (" + ITERATIONS + " itérations) :");
        long start = System.currentTimeMillis();
        for (int i = 0; i < ITERATIONS; i++) {
            emf.unwrap(org.hibernate.SessionFactory.class).getCache().evictAllRegions();
            EntityManager em = emf.createEntityManager();
            try {
                Auteur a = em.find(Auteur.class, (long) (i % 4) + 1);
                a.getLivres().size(); // force le chargement lazy
            } finally {
                em.close();
            }
        }
        System.out.println("Temps sans cache : " + (System.currentTimeMillis() - start) + " ms");

        // --- Avec cache : le cache se réchauffe naturellement ---
        resetStatistics();
        System.out.println("\nTest AVEC cache (" + ITERATIONS + " itérations) :");
        start = System.currentTimeMillis();
        for (int i = 0; i < ITERATIONS; i++) {
            EntityManager em = emf.createEntityManager();
            try {
                Auteur a = em.find(Auteur.class, (long) (i % 4) + 1);
                a.getLivres().size();
            } finally {
                em.close();
            }
        }
        System.out.println("Temps avec cache : " + (System.currentTimeMillis() - start) + " ms");
        printStatistics("Comparaison avec cache (" + ITERATIONS + " itérations)");
    }
}
