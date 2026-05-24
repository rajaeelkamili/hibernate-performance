package com.example;

import com.example.service.DataInitService;
import com.example.service.PerformanceTestService;

import javax.persistence.EntityManagerFactory;
import javax.persistence.Persistence;

public class App {

    public static void main(String[] args) {
        EntityManagerFactory emf = Persistence.createEntityManagerFactory("hibernate-performance");

        try {
            // ── Initialisation des données ─────────────────────────────────
            DataInitService dataInitService = new DataInitService(emf);
            dataInitService.initData();

            PerformanceTestService perf = new PerformanceTestService(emf);

            // ── TEST 1 : Problème N+1 sans optimisation ───────────────────
            System.out.println("\n\n=========================================");
            System.out.println("  TEST 1 : PROBLÈME N+1 SANS OPTIMISATION");
            System.out.println("=========================================");
            perf.testN1Problem();

            // ── TEST 2 : JOIN FETCH ───────────────────────────────────────
            System.out.println("\n\n=========================================");
            System.out.println("  TEST 2 : RÉSOLUTION AVEC JOIN FETCH");
            System.out.println("=========================================");
            perf.testJoinFetch();

            // ── TEST 3 : Entity Graphs ────────────────────────────────────
            System.out.println("\n\n=========================================");
            System.out.println("  TEST 3 : RÉSOLUTION AVEC ENTITY GRAPHS");
            System.out.println("=========================================");
            perf.testEntityGraph();

            // ── TEST 4 : Cache de second niveau ──────────────────────────
            System.out.println("\n\n=========================================");
            System.out.println("  TEST 4 : CACHE DE SECOND NIVEAU");
            System.out.println("=========================================");
            perf.testSecondLevelCache();

            // ── TEST 5 : Comparaison performances ────────────────────────
            System.out.println("\n\n=========================================");
            System.out.println("  TEST 5 : COMPARAISON DES PERFORMANCES");
            System.out.println("=========================================");
            perf.testPerformanceComparison();

        } finally {
            emf.close();
        }
    }
}
