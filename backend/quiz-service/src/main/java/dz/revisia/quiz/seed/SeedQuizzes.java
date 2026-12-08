package dz.revisia.quiz.seed;

import dz.revisia.quiz.entity.Difficulty;
import java.util.List;

/**
 * The content of the 3 sample quizzes (2 written by hand, the 3rd generated once by the AI), based on the 2 sample courses of
 * course-service (ids 1 and 2). To change a question or add one, edit this file and re-seed.
 */
final class SeedQuizzes {

    /** A question: text, explanation, the 4 choices and the position (1 to 4) of the correct one. */
    record SeedQuestion(String text, String explanation, int correct, String a, String b, String c, String d) {
        List<String> choices() {
            return List.of(a, b, c, d);
        }
    }

    record SeedQuiz(long id, long courseId, String title, Difficulty difficulty, List<SeedQuestion> questions) { }

    private SeedQuizzes() { }

    static final List<SeedQuiz> ALL = List.of(
            new SeedQuiz(1, 1, "Introduction aux microservices", Difficulty.EASY, List.of(
                    new SeedQuestion(
                            "Quel principe garantit l'indépendance des microservices pour leurs données ?",
                            "C'est le principe de la base de données par service : un service ne lit jamais la base d'un autre, il l'interroge par son interface (REST ou gRPC).",
                            2,
                            "Tous les services partagent une seule base de données",
                            "Chaque service possède sa propre base de données",
                            "Les données sont stockées uniquement dans la passerelle",
                            "Chaque service lit directement la base des autres services"),
                    new SeedQuestion(
                            "À quoi sert le serveur de découverte, par exemple Eureka ?",
                            "C'est un annuaire : chaque service s'y enregistre avec son nom et son adresse, et les autres services le consultent pour retrouver un service à partir de son nom.",
                            4,
                            "À chiffrer les mots de passe des utilisateurs",
                            "À stocker les fichiers de configuration de tous les services",
                            "À afficher les pages web aux utilisateurs",
                            "À servir d'annuaire où les services s'enregistrent avec leur nom et leur adresse"),
                    new SeedQuestion(
                            "Quel est le rôle de la passerelle d'API (API gateway) ?",
                            "La passerelle est le point d'entrée unique : le navigateur ne connaît qu'elle, elle route chaque requête vers le bon service, gère le CORS et vérifie l'identité de l'utilisateur.",
                            1,
                            "Être le point d'entrée unique, router les requêtes et vérifier l'identité",
                            "Générer les questions des quiz",
                            "Stocker les données des utilisateurs",
                            "Compiler le code des services"),
                    new SeedQuestion(
                            "Quel est un inconvénient d'une application monolithique ?",
                            "Dans un monolithe, toutes les fonctionnalités sont déployées en un bloc : la moindre modification oblige à tester et à redéployer toute l'application.",
                            3,
                            "Elle ne peut pas utiliser de base de données",
                            "Elle est impossible à démarrer",
                            "La moindre modification oblige à tester et à redéployer toute l'application",
                            "Elle ne peut avoir qu'un seul utilisateur"),
                    new SeedQuestion(
                            "Que signifie une communication asynchrone entre services ?",
                            "En asynchrone, l'appelant n'attend pas : le service répond tout de suite et le travail long continue en arrière-plan, comme la génération d'un quiz par l'IA.",
                            2,
                            "L'appelant attend toujours la réponse sans rien faire",
                            "Le service répond immédiatement et le travail long continue en arrière-plan",
                            "Les services n'échangent aucune donnée",
                            "Les messages sont toujours envoyés par courrier électronique"))),

            new SeedQuiz(2, 2, "REST, GraphQL et gRPC", Difficulty.MEDIUM, List.of(
                    new SeedQuestion(
                            "Quel verbe HTTP utilise-t-on en REST pour créer une ressource ?",
                            "POST crée une ressource. GET lit, PUT remplace et DELETE supprime.",
                            3,
                            "GET",
                            "DELETE",
                            "POST",
                            "PATCH"),
                    new SeedQuestion(
                            "Quel code de statut HTTP indique que la ressource demandée n'existe pas ?",
                            "404 signifie « ressource introuvable ». 201 indique une création réussie, 401 un utilisateur non authentifié et 403 un accès interdit.",
                            1,
                            "404",
                            "201",
                            "401",
                            "403"),
                    new SeedQuestion(
                            "Quels problèmes de REST GraphQL évite-t-il en laissant le client choisir ses champs ?",
                            "GraphQL évite le sur-chargement (champs inutiles dans la réponse) et le sous-chargement (plusieurs requêtes pour réunir les données d'un écran).",
                            4,
                            "Les erreurs de syntaxe dans le JSON",
                            "Le chiffrement des mots de passe",
                            "La lenteur de la base de données",
                            "Le sur-chargement et le sous-chargement des données"),
                    new SeedQuestion(
                            "Où est écrit le contrat d'un service gRPC ?",
                            "Le contrat est écrit dans un fichier .proto au format Protocol Buffers ; un compilateur génère le code du client et du serveur, qui ont ainsi la même structure de messages.",
                            2,
                            "Dans une page HTML",
                            "Dans un fichier .proto au format Protocol Buffers",
                            "Dans un fichier PDF",
                            "Dans un mot de passe"),
                    new SeedQuestion(
                            "Pourquoi gRPC est-il surtout utilisé entre services internes ?",
                            "Les navigateurs ne parlent pas gRPC directement : REST ou GraphQL sont donc utilisés entre le navigateur et le serveur, et gRPC entre nos propres services.",
                            1,
                            "Parce que les navigateurs ne parlent pas gRPC directement",
                            "Parce qu'il ne fonctionne qu'avec des images",
                            "Parce qu'il est plus lent que REST",
                            "Parce qu'il n'utilise pas le réseau"))),

            // Backup quiz: generated once by the real AI from course 1, reviewed by the teacher, kept as is.
            // For the demo, in case the AI is slow or unreachable.
            new SeedQuiz(3, 1, "Microservices : quiz de secours", Difficulty.MEDIUM, List.of(
                    new SeedQuestion(
                            "Quelle est la principale contrainte liée à la gestion des données dans une architecture microservices ?",
                            "Le cours précise que chaque microservice possède ses propres données et ne doit pas accéder à celles des autres, ce qui oblige l'application à gérer la cohérence des données.",
                            2,
                            "Chaque service doit obligatoirement utiliser le même type de base de données pour garantir l'interopérabilité.",
                            "La cohérence des données entre les différents services doit être gérée par l'application elle-même.",
                            "Un service peut lire directement la base de données d'un autre service pour optimiser les performances.",
                            "Toutes les données doivent être centralisées dans une base de données unique partagée par tous les services."),
                    new SeedQuestion(
                            "Quel est le rôle du serveur de découverte (ex: Eureka) dans une architecture microservices ?",
                            "Le serveur de découverte fonctionne comme un annuaire où les services s'enregistrent et se retrouvent par leur nom plutôt que par une adresse fixe.",
                            3,
                            "Il sert de point d'entrée unique pour toutes les requêtes provenant du navigateur.",
                            "Il centralise tous les fichiers de configuration (ports, mots de passe) pour faciliter leur modification.",
                            "Il agit comme un annuaire permettant aux services de localiser les autres services par leur nom.",
                            "Il vérifie l'identité des utilisateurs via des jetons JWT avant de transmettre les requêtes."),
                    new SeedQuestion(
                            "Pourquoi privilégier une communication asynchrone plutôt qu'une communication synchrone ?",
                            "La communication asynchrone permet de ne pas faire attendre l'appelant, ce qui est utile pour les tâches longues, contrairement à la communication synchrone qui bloque l'appelant.",
                            1,
                            "Pour éviter de bloquer l'appelant pendant le traitement d'une tâche longue.",
                            "Pour garantir que l'utilisateur reçoit une réponse immédiate à chaque étape du processus.",
                            "Pour simplifier la compréhension et le développement de la logique métier.",
                            "Pour permettre aux services de partager directement leurs bases de données sans latence."),
                    new SeedQuestion(
                            "Quelle est la fonction principale de la passerelle d'API (API gateway) ?",
                            "La passerelle d'API est le point d'entrée unique qui route les requêtes vers le bon service et gère des aspects comme la sécurité (JWT) et le CORS.",
                            4,
                            "Gérer la mise à l'échelle automatique des services les plus sollicités.",
                            "Découper l'application en petits services indépendants selon les domaines métiers.",
                            "Assurer la persistance des données de chaque microservice.",
                            "Servir de point d'entrée unique pour router les requêtes et vérifier l'identité de l'utilisateur."),
                    new SeedQuestion(
                            "Parmi les propositions suivantes, quel est un inconvénient majeur de l'architecture en microservices ?",
                            "Le cours souligne que la complexité de gestion (réseau, supervision, cohérence) est un inconvénient majeur, rendant les microservices parfois inadaptés aux petites applications.",
                            2,
                            "L'impossibilité de choisir des technologies différentes pour chaque service.",
                            "La complexité accrue liée à la gestion du réseau, de la supervision et des pannes partielles.",
                            "La difficulté de déployer les services de manière indépendante.",
                            "L'obligation de tester et redéployer toute l'application à chaque modification.")
)));
}
