import java.io.*;
import java.net.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Cliente {
    private static final String HOST = "localhost";
    private static final int PUERTO = 5000;
    private static DateTimeFormatter formatoHora = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static String nombreUsuario;

    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║     BIENVENIDO AL CLIENTE SOCKET      ║");
        System.out.println("╚════════════════════════════════════════╝\n");

        System.out.print("Ingrese su nombre de usuario: ");
        BufferedReader lecturaConsola = new BufferedReader(new InputStreamReader(System.in));
        try {
            nombreUsuario = lecturaConsola.readLine();
            if (nombreUsuario == null || nombreUsuario.trim().isEmpty()) {
                nombreUsuario = "Usuario" + System.currentTimeMillis();
            }
        } catch (IOException e) {
            System.err.println("[ERROR] Error al leer el nombre de usuario");
            return;
        }

        System.out.println("\n[CLIENTE] Conectando con el servidor en " + HOST + ":" + PUERTO + "...\n");

        try (Socket socketCliente = new Socket(HOST, PUERTO);
             BufferedReader lecturaServidor = new BufferedReader(new InputStreamReader(socketCliente.getInputStream()));
             PrintWriter envioAlServidor = new PrintWriter(new OutputStreamWriter(socketCliente.getOutputStream()), true)) {

            System.out.println("[CLIENTE] Conectado al servidor exitosamente!");
            System.out.println("====== Bienvenido, " + nombreUsuario + " ======\n");

            // Enviar nombre de usuario al servidor
            envioAlServidor.println(nombreUsuario);

            // Mostrar menú de ayuda
            mostrarMenu();

            // Iniciar hilo para recibir mensajes del servidor
            Thread receptorMensajes = new Thread(new ReceptorMensajes(lecturaServidor));
            receptorMensajes.setDaemon(true);
            receptorMensajes.start();

            // Leer mensajes del usuario y enviarlos al servidor
            String comandoUsuario;
            while (true) {
                System.out.print("[" + obtenerHora() + "] [TÚ] ");
                comandoUsuario = lecturaConsola.readLine();

                if (comandoUsuario == null || comandoUsuario.isEmpty()) {
                    continue;
                }

                envioAlServidor.println(comandoUsuario);

                if (comandoUsuario.equalsIgnoreCase("salida")) {
                    System.out.println("[" + obtenerHora() + "] [CLIENTE] Desconectando...\n");
                    break;
                }
            }

            socketCliente.close();
            System.out.println("[CLIENTE] Conexión cerrada.");

        } catch (ConnectException errorConexion) {
            System.err.println("[ERROR] No se pudo conectar al servidor. ¿Está ejecutándose?");
        } catch (IOException errorIO) {
            System.err.println("[ERROR] Error de comunicación: " + errorIO.getMessage());
        }
    }

    private static void mostrarMenu() {
        System.out.println("\n╔═══════════════════════════════════════════════════════════╗");
        System.out.println("║          COMANDOS DISPONIBLES                         ║");
        System.out.println("╠═══════════════════════════════════════════════════════════╣");
        System.out.println("║  ANÁLISIS DE TEXTO:                                       ║");
        System.out.println("║    *VOCALES \"texto\"              - Cuenta las vocales      ║");
        System.out.println("║    *CONSONANTES \"texto\"          - Cuenta consonantes      ║");
        System.out.println("║                                                           ║");
        System.out.println("║  UTILIDADES:                                              ║");
        System.out.println("║    *FECHA                          - Fecha y hora actual    ║");
        System.out.println("║    *CLIENTES                       - Lista clientes conn.   ║");
        System.out.println("║    *MENSAJE @usuario \"contenido\"  - Envía mensaje privado ║");
        System.out.println("║                                                           ║");
        System.out.println("║  GENERAL:                                                 ║");
        System.out.println("║    salida                          - Desconectar           ║");
        System.out.println("╚═══════════════════════════════════════════════════════════╝\n");
    }

    private static String obtenerHora() {
        return LocalDateTime.now().format(formatoHora);
    }

    // Clase interna para recibir mensajes del servidor en un hilo separado
    static class ReceptorMensajes implements Runnable {
        private BufferedReader lecturaServidor;

        public ReceptorMensajes(BufferedReader lecturaServidor) {
            this.lecturaServidor = lecturaServidor;
        }

        @Override
        public void run() {
            try {
                String respuestaServidor;
                while ((respuestaServidor = lecturaServidor.readLine()) != null) {
                    System.out.println("\n[" + obtenerHora() + "] [SERVIDOR] " + respuestaServidor);
                    System.out.print("[" + obtenerHora() + "] [TÚ] ");
                } 
            } catch (IOException e) {
                System.err.println("[ERROR] Conexión perdida con el servidor");
            }
        }
    }
}
