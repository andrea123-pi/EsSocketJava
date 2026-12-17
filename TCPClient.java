
import java.io.*;
import java.net.*;

public class TCPClient {

    static final Object stampaLock = new Object();

    static volatile boolean garaLive = false;
    static volatile boolean connesso = true;

    public static void main(String[] args) {

        String serverName = "localhost";
        int port = 1234;

        try {

            BufferedReader keyboardInput =
                new BufferedReader(
                    new InputStreamReader(System.in)
                );

            Socket clientSocket =
                    new Socket(serverName, port);

            DataOutputStream outToServer =
                new DataOutputStream(
                    clientSocket.getOutputStream()
                );

            BufferedReader fromServer =
                new BufferedReader(
                    new InputStreamReader(
                        clientSocket.getInputStream()
                    )
                );

            System.out.println("Connesso a Race Simulator!");

            System.out.print("Nickname: ");

            String nickname = keyboardInput.readLine();

            outToServer.writeBytes(nickname + "\n");
            outToServer.flush();

            Thread ricevitore = new Thread(() -> {

                try {

                    String messaggio;

                    while ((messaggio =
                            fromServer.readLine()) != null) {

                        gestisciMessaggio(messaggio);
                    }

                } catch (IOException e) {

                    if (connesso) {
                        System.out.println(
                            "\nConnessione interrotta."
                        );
                    }

                } finally {

                    connesso = false;
                }
            });

            ricevitore.setDaemon(true);
            ricevitore.start();

            boolean continua = true;

            while (continua && connesso) {

                if (!garaLive) {
                    mostraMenu();
                }

                System.out.print("\nComando: ");

                String scelta = keyboardInput.readLine();

                if (scelta == null) {
                    break;
                }

                switch (scelta) {

                    case "1":

                        invia(outToServer, "HORSES");
                        break;

                    case "2":

                        System.out.print("Numero cavallo: ");

                        String cavallo =
                                keyboardInput.readLine();

                        System.out.print("Importo puntata: ");

                        String importo =
                                keyboardInput.readLine();

                        invia(
                            outToServer,
                            "BET|" + cavallo + "|" + importo
                        );

                        break;

                    case "3":

                        invia(outToServer, "START");
                        break;

                    case "4":

                        invia(outToServer, "BALANCE");
                        break;

                    case "5":

                        invia(outToServer, "RANK");
                        break;

                    case "0":

                        invia(outToServer, "QUIT");
                        continua = false;
                        break;

                    default:

                        System.out.println("Scelta non valida.");
                }
            }

            connesso = false;
            clientSocket.close();

        } catch (IOException e) {

            System.out.println(
                "Errore client: " + e.getMessage()
            );
        }
    }

    static void invia(
            DataOutputStream out,
            String messaggio) throws IOException {

        out.writeBytes(messaggio + "\n");
        out.flush();
    }

    static void mostraMenu() {

        synchronized (stampaLock) {

            System.out.println();
            System.out.println("======================================");
            System.out.println("           RACE SIMULATOR");
            System.out.println("======================================");
            System.out.println("1. Visualizza cavalli e quote");
            System.out.println("2. Effettua puntata");
            System.out.println("3. Avvia gara condivisa");
            System.out.println("4. Visualizza saldo");
            System.out.println("5. Classifica");
            System.out.println("0. Esci");
            System.out.println("======================================");
        }
    }

    static void gestisciMessaggio(String messaggio) {

        synchronized (stampaLock) {

            if (messaggio.startsWith("MSG|")) {

                System.out.println(
                    "\n" + messaggio.substring(4)
                );

            } else if (messaggio.startsWith("START|")) {

                garaLive = true;

                pulisciSchermo();

                System.out.println(
                    "======================================"
                );

                System.out.println("          GARA IN PARTENZA!");

                System.out.println(
                    "======================================"
                );

                System.out.println(messaggio.substring(6));

            } else if (messaggio.startsWith("LIVE|")) {

                garaLive = true;

                mostraGara(messaggio);

            } else if (messaggio.startsWith("RESULT|")) {

                String[] dati =
                        messaggio.split("\\|", 3);

                garaLive = false;

                System.out.println();

                System.out.println(
                    "======================================"
                );

                System.out.println("             TRAGUARDO!");

                System.out.println(
                    "======================================"
                );

                System.out.println(
                    "VINCITORE: " + dati[2]
                );

                System.out.println(
                    "======================================"
                );
            }
        }
    }

    static void mostraGara(String messaggio) {

        String[] parti =
                messaggio.split("\\|", 3);

        if (parti.length < 3) {
            return;
        }

        int metri = Integer.parseInt(parti[1]);

        String[] cavalli =
                parti[2].split(";");

        pulisciSchermo();

        System.out.println(
            "======================================"
        );

        System.out.println(
            "          RACE SIMULATOR LIVE"
        );

        System.out.println(
            "======================================"
        );

        System.out.println(
            "Distanza: " + metri + " / 1000 metri"
        );

        System.out.println();

        for (String elemento : cavalli) {

            String[] dati =
                    elemento.split(":");

            if (dati.length != 3) {
                continue;
            }

            String nome =
                    dati[1].replace('_', ' ');

            int posizione =
                    Integer.parseInt(dati[2]);

            int avanzamento =
                    Math.min(30, posizione * 30 / 100);

            StringBuilder barra =
                    new StringBuilder();

            for (int i = 0; i < avanzamento; i++) {
                barra.append('=');
            }

            barra.append('>');

            for (int i = avanzamento; i < 30; i++) {
                barra.append(' ');
            }

            System.out.printf(
                "%-13s |%s| TRAGUARDO %d%%%n",
                nome,
                barra,
                posizione
            );
        }

        System.out.println();

        System.out.println(
            "La gara si aggiorna automaticamente..."
        );
    }

    static void pulisciSchermo() {

        System.out.print("\033[H\033[2J");
        System.out.flush();
    }
}
