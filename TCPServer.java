
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class TCPServer {

    static final int PORT = 1234;
    static final int METRI = 1000;

    static final Map<String, Giocatore> giocatori =
            new ConcurrentHashMap<>();

    static final Map<String, ClientHandler> clientConnessi =
            new ConcurrentHashMap<>();

    static final Cavallo[] cavalli = {
        new Cavallo(1, "THUNDER", 2.20, 0.30),
        new Cavallo(2, "BLACK_FIRE", 3.00, 0.24),
        new Cavallo(3, "STORM", 4.00, 0.19),
        new Cavallo(4, "LIGHTNING", 5.50, 0.16),
        new Cavallo(5, "WILD_HORSE", 8.00, 0.11)
    };

    static final Object lock = new Object();
    static boolean garaInCorso = false;

    public static void main(String[] args) {

        try {
            ServerSocket listeningSocket =
                    new ServerSocket(PORT);

            System.out.println("================================");
            System.out.println("       RACE SIMULATOR SERVER");
            System.out.println("================================");
            System.out.println("Server in ascolto sulla porta " + PORT);

            while (true) {

                Socket connectionSocket =
                        listeningSocket.accept();

                System.out.println("Nuovo client connesso!");

                Thread t = new Thread(
                    new ClientHandler(connectionSocket)
                );

                t.start();
            }

        } catch (IOException e) {
            System.out.println("Errore server: " + e.getMessage());
        }
    }

    static void invia(ClientHandler client, String messaggio) {

        try {
            synchronized (client.out) {
                client.out.writeBytes(messaggio + "\n");
                client.out.flush();
            }

        } catch (IOException e) {
            System.out.println("Errore invio messaggio.");
        }
    }

    static void broadcast(String messaggio) {

        for (ClientHandler client : clientConnessi.values()) {
            invia(client, messaggio);
        }
    }

    static Cavallo cercaCavallo(int id) {

        for (Cavallo c : cavalli) {

            if (c.id == id) {
                return c;
            }
        }

        return null;
    }

    static String elencoCavalli() {

        StringBuilder sb =
                new StringBuilder("========== CAVALLI E QUOTE ==========");

        for (Cavallo c : cavalli) {

            sb.append(" | ")
              .append(c.id)
              .append(":")
              .append(c.nome)
              .append(":")
              .append(c.quota);
        }

        return sb.toString();
    }

    static String classifica() {

        List<Giocatore> lista =
                new ArrayList<>(giocatori.values());

        lista.sort((a, b) ->
            Integer.compare(b.crediti, a.crediti)
        );

        StringBuilder sb =
                new StringBuilder("========== CLASSIFICA ==========");

        int posizione = 1;

        for (Giocatore g : lista) {

            sb.append(" | ")
              .append(posizione++)
              .append(":")
              .append(g.nome)
              .append(":")
              .append(g.crediti);
        }

        return sb.toString();
    }

    static void avviaGara() {

        synchronized (lock) {

            if (garaInCorso) {
                broadcast("MSG|La gara e gia in corso.");
                return;
            }

            boolean ciSonoPuntate = false;

            for (Giocatore g : giocatori.values()) {

                synchronized (g) {

                    if (g.importoPuntato > 0) {
                        ciSonoPuntate = true;
                    }
                }
            }

            if (!ciSonoPuntate) {
                broadcast("MSG|Non ci sono puntate.");
                return;
            }

            garaInCorso = true;
        }

        broadcast("START|La gara sta per iniziare!");

        Thread gara = new Thread(TCPServer::simulaGara);
        gara.start();
    }

    static void simulaGara() {

        int[] posizioni = new int[cavalli.length];

        Random random = new Random();

        int vincitore = -1;

        try {

            Thread.sleep(1200);

            broadcast("MSG|PARTENZA! VIA!");

            while (vincitore == -1) {

                Thread.sleep(350);

                for (int i = 0; i < cavalli.length; i++) {

                    double fattore =
                            0.65 + cavalli[i].probabilita * 1.5;

                    int avanzamento =
                            2 + random.nextInt(5)
                            + (int)(fattore * 2);

                    posizioni[i] += avanzamento;

                    if (posizioni[i] > 100) {
                        posizioni[i] = 100;
                    }

                    if (posizioni[i] >= 100 && vincitore == -1) {
                        vincitore = i;
                    }
                }

                int massimo = 0;

                for (int p : posizioni) {
                    massimo = Math.max(massimo, p);
                }

                int distanza = massimo * 10;

                StringBuilder aggiornamento =
                        new StringBuilder("LIVE|");

                aggiornamento.append(distanza).append("|");

                for (int i = 0; i < cavalli.length; i++) {

                    if (i > 0) {
                        aggiornamento.append(";");
                    }

                    aggiornamento.append(cavalli[i].id)
                        .append(":")
                        .append(cavalli[i].nome)
                        .append(":")
                        .append(posizioni[i]);
                }

                broadcast(aggiornamento.toString());
            }

            Cavallo cavalloVincitore =
                    cavalli[vincitore];

            Map<String, String> risultati =
                    new LinkedHashMap<>();

            for (Giocatore g : giocatori.values()) {

                synchronized (g) {

                    if (g.importoPuntato > 0) {

                        if (g.cavalloScelto ==
                                cavalloVincitore.id) {

                            int vincita = (int)Math.round(
                                g.importoPuntato *
                                cavalloVincitore.quota
                            );

                            g.crediti += vincita;

                            risultati.put(
                                g.nome,
                                "VINTO +" + vincita
                            );

                        } else {

                            risultati.put(
                                g.nome,
                                "PERSO -" + g.importoPuntato
                            );
                        }

                        g.importoPuntato = 0;
                        g.cavalloScelto = 0;
                    }
                }
            }

            broadcast(
                "RESULT|" +
                cavalloVincitore.id +
                "|" +
                cavalloVincitore.nome
            );

            for (Map.Entry<String, String> entry :
                    risultati.entrySet()) {

                broadcast(
                    "MSG|" +
                    entry.getKey() +
                    ": " +
                    entry.getValue()
                );
            }

            broadcast("MSG|Classifica aggiornata!");

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

        } finally {

            synchronized (lock) {
                garaInCorso = false;
            }
        }
    }

    static class ClientHandler implements Runnable {

        Socket socket;

        BufferedReader in;
        DataOutputStream out;

        String nickname;

        ClientHandler(Socket socket) {
            this.socket = socket;
        }

        public void run() {

            try {

                in = new BufferedReader(
                    new InputStreamReader(
                        socket.getInputStream()
                    )
                );

                out = new DataOutputStream(
                    socket.getOutputStream()
                );

                invia(this, "MSG|Inserisci il tuo nickname:");

                nickname = in.readLine();

                if (nickname == null ||
                        nickname.trim().isEmpty()) {

                    invia(this, "MSG|Nickname non valido.");
                    return;
                }

                nickname = nickname.trim();

                Giocatore nuovo =
                        new Giocatore(nickname);

                Giocatore esistente =
                        giocatori.putIfAbsent(nickname, nuovo);

                Giocatore giocatore =
                        (esistente == null) ? nuovo : esistente;

                ClientHandler precedente =
                        clientConnessi.putIfAbsent(nickname, this);

                if (precedente != null) {

                    invia(this, "MSG|Nickname gia utilizzato.");
                    return;
                }

                invia(this,
                    "MSG|Benvenuto " + nickname +
                    "! Saldo: " + giocatore.crediti + " crediti.");

                invia(this,
                    "MSG|Comandi: HORSES, BET|id|importo, START, BALANCE, RANK, QUIT.");

                String richiesta;

                while ((richiesta = in.readLine()) != null) {

                    gestisciComando(richiesta, giocatore);
                }

            } catch (IOException e) {

                System.out.println(
                    "Client disconnesso: " + nickname
                );

            } finally {

                if (nickname != null) {

                    clientConnessi.remove(nickname, this);
                }

                try {
                    socket.close();
                } catch (IOException e) {
                    System.out.println(e.getMessage());
                }
            }
        }

        void gestisciComando(
                String richiesta,
                Giocatore giocatore) {

            String[] dati = richiesta.split("\\|");

            if (richiesta.equals("HORSES")) {

                invia(this, "MSG|" + elencoCavalli());

            } else if (dati[0].equals("BET")) {

                if (dati.length != 3) {
                    invia(this, "MSG|Formato puntata non valido.");
                    return;
                }

                try {

                    int id = Integer.parseInt(dati[1]);
                    int importo = Integer.parseInt(dati[2]);

                    Cavallo cavallo = cercaCavallo(id);

                    synchronized (lock) {

                        if (garaInCorso) {
                            invia(this, "MSG|Gara in corso.");
                            return;
                        }

                        synchronized (giocatore) {

                            if (cavallo == null) {

                                invia(this, "MSG|Cavallo non valido.");

                            } else if (importo <= 0) {

                                invia(this, "MSG|Importo non valido.");

                            } else if (giocatore.importoPuntato > 0) {

                                invia(this, "MSG|Hai gia effettuato una puntata.");

                            } else if (importo > giocatore.crediti) {

                                invia(this, "MSG|Crediti insufficienti.");

                            } else {

                                giocatore.crediti -= importo;

                                giocatore.importoPuntato = importo;
                                giocatore.cavalloScelto = id;

                                invia(this,
                                    "MSG|Puntata registrata su " +
                                    cavallo.nome +
                                    " a quota " + cavallo.quota +
                                    ". Saldo: " + giocatore.crediti);

                                broadcast(
                                    "MSG|" + nickname +
                                    " ha effettuato una puntata."
                                );
                            }
                        }
                    }

                } catch (NumberFormatException e) {

                    invia(this, "MSG|Inserisci numeri validi.");
                }

            } else if (richiesta.equals("START")) {

                avviaGara();

            } else if (richiesta.equals("BALANCE")) {

                invia(this,
                    "MSG|Saldo: " +
                    giocatore.crediti + " crediti.");

            } else if (richiesta.equals("RANK")) {

                invia(this, "MSG|" + classifica());

            } else if (richiesta.equals("QUIT")) {

                invia(this, "MSG|Arrivederci!");

                try {
                    socket.close();
                } catch (IOException e) {
                    System.out.println(e.getMessage());
                }

            } else {

                invia(this, "MSG|Comando non riconosciuto.");
            }
        }
    }

    static class Cavallo {

        int id;
        String nome;
        double quota;
        double probabilita;

        Cavallo(
                int id,
                String nome,
                double quota,
                double probabilita) {

            this.id = id;
            this.nome = nome;
            this.quota = quota;
            this.probabilita = probabilita;
        }
    }

    static class Giocatore {

        String nome;
        int crediti = 1000;

        int importoPuntato = 0;
        int cavalloScelto = 0;

        Giocatore(String nome) {
            this.nome = nome;
        }
    }
}
