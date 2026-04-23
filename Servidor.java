import java.io.*;
import java.net.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Servidor {
    private static final int PUERTO = 5000;
    private static DateTimeFormatter formatoHora = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static DateTimeFormatter formatoFecha = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static Set<String> clientesConectados = Collections.synchronizedSet(new HashSet<>());
    private static Map<String, PrintWriter> clientesActivos = Collections.synchronizedMap(new HashMap<>());
    private static PrintWriter logWriter;

    static {
        try {
            logWriter = new PrintWriter(new FileWriter("servidor_logs.txt", true), true);
        } catch (IOException e) {
            System.err.println("[ERROR] No se pudo crear el archivo de logs: " + e.getMessage());
        }
    }



    //main del servidor solo hace el mínimo para las conexiones 
    public static void main(String[] args) {
        loggear("[SERVIDOR] Iniciando servidor en puerto " + PUERTO + "...");
        System.out.println("[SERVIDOR] Iniciando servidor en puerto " + PUERTO + "...");
        
        try (ServerSocket socketServidor = new ServerSocket(PUERTO)) {
            loggear("[SERVIDOR] Servidor listo esperando conexiones...\n");
            System.out.println("[SERVIDOR] Servidor listo esperando conexiones...\n");
            

            //la creación de hilos esta adentro del while para poder tener varios clientes en simultáneo
            while (true) {
                Socket socketCliente = socketServidor.accept();
                loggear("[" + obtenerHora() + "] [SERVIDOR] Nuevo cliente conectado desde: " 
                    + socketCliente.getInetAddress().getHostAddress());
                System.out.println("[" + obtenerHora() + "] [SERVIDOR] Nuevo cliente conectado desde: " 
                    + socketCliente.getInetAddress().getHostAddress());
                
                
                Thread hiloCliente = new Thread(new ManejadorCliente(socketCliente));
                hiloCliente.start();
            }
        } catch (IOException errorIO) {
            loggear("[ERROR] Error en el servidor: " + errorIO.getMessage());
            System.err.println("[ERROR] Error en el servidor: " + errorIO.getMessage());
        } finally {
            if (logWriter != null) {
                logWriter.close();
            }
        }
    }

    // Clase interna para manejar cada cliente en un hilo separado
    static class ManejadorCliente implements Runnable {
        private Socket socketCliente;
        private String nombreUsuario;



        public ManejadorCliente(Socket socket) {
            this.socketCliente = socket;
        }

        @Override
        //Este run 
        public void run() {
            try (BufferedReader lecturaCliente = new BufferedReader(new InputStreamReader(socketCliente.getInputStream()));
                 PrintWriter envioAlCliente = new PrintWriter(new OutputStreamWriter(socketCliente.getOutputStream()), true)) {



                // lo primero que recibo es el nombre de usuario
                nombreUsuario = lecturaCliente.readLine();
                if (nombreUsuario != null && !nombreUsuario.isEmpty()) {
                    clientesConectados.add(nombreUsuario);
                    clientesActivos.put(nombreUsuario, envioAlCliente);
                    loggear("[" + obtenerHora() + "] [SERVIDOR] Usuario '" + nombreUsuario + "' se conectó\n");
                    System.out.println("[" + obtenerHora() + "] [SERVIDOR] Usuario '" + nombreUsuario + "' se conectó\n");
                }



                String comandoRecibido;


                while ((comandoRecibido = lecturaCliente.readLine()) != null) {
                    loggear("[" + obtenerHora() + "] [" + nombreUsuario + "] " + comandoRecibido);
                    System.out.println("[" + obtenerHora() + "] [" + nombreUsuario + "] " + comandoRecibido);

                    if (comandoRecibido.equalsIgnoreCase("salida")) {
                        loggear("[" + obtenerHora() + "] [SERVIDOR] Usuario '" + nombreUsuario + "' desconectado\n");
                        System.out.println("[" + obtenerHora() + "] [SERVIDOR] Usuario '" + nombreUsuario + "' desconectado\n");
                        envioAlCliente.println("Desconexión confirmada. ¡Hasta luego!");
                        break;
                    }

                    String respuestaServidor = procesarComando(comandoRecibido, this);
                    loggear("[" + obtenerHora() + "] [ENVIANDO] " + respuestaServidor);
                    System.out.println("[" + obtenerHora() + "] [ENVIANDO] " + respuestaServidor);
                    envioAlCliente.println(respuestaServidor);
                }

                if (nombreUsuario != null) {
                    clientesConectados.remove(nombreUsuario);
                    clientesActivos.remove(nombreUsuario);
                }


                //finalmente se desconecta el cliente y se cierra el socket
                socketCliente.close();

            } catch (IOException errorIO) {
                loggear("[ERROR] Error manejando cliente: " + errorIO.getMessage());
                System.err.println("[ERROR] Error manejando cliente: " + errorIO.getMessage());
            }
        }
    }

    private static String procesarComando(String mensajeCliente, ManejadorCliente manejador) {
        // Formato esperado: *COMANDO "contenido"
        if (mensajeCliente.startsWith("*")) {
            String[] partesComando = mensajeCliente.split(" ", 2);
            String tipoComando = partesComando[0].substring(1).toUpperCase();

            if (tipoComando.equals("VOCALES")) {
                if (partesComando.length > 1) {
                    String textoIngresado = partesComando[1].replaceAll("\"", "");
                    int totalVocales = contarVocales(textoIngresado);
                    return "El texto \"" + textoIngresado + "\" contiene " + totalVocales + " vocales.";
                } else {
                    return "Error: Formato incorrecto. Use: *VOCALES \"texto\"";
                }
            } else if (tipoComando.equals("CONSONANTES")) {
                if (partesComando.length > 1) {
                    String textoIngresado = partesComando[1].replaceAll("\"", "");
                    int totalConsonantes = contarConsonantes(textoIngresado);
                    return "El texto \"" + textoIngresado + "\" contiene " + totalConsonantes + " consonantes.";
                } else {
                    return "Error: Formato incorrecto. Use: *CONSONANTES \"texto\"";
                }
            }// maneja las otras funciones
             else if (tipoComando.equals("FECHA")) {
                return "Fecha y hora actual: " + LocalDateTime.now().format(formatoFecha);
            } else if (tipoComando.equals("CLIENTES")) {
                return "Clientes conectados: " + clientesConectados.size() + " - " + clientesConectados;
            } else if (tipoComando.equals("MENSAJE")) {
                if (partesComando.length > 1) {
                    String mensaje = partesComando[1];
                    // Formato: @usuario "contenido"
                    int indexComillas = mensaje.indexOf("\"");
                    if (indexComillas != -1) {
                        String usuarioDestino = mensaje.substring(0, indexComillas).trim().replace("@", "");
                        String contenido = mensaje.substring(indexComillas + 1, mensaje.lastIndexOf("\"")).trim();
                        enviarMensaje(manejador.nombreUsuario, usuarioDestino, contenido);
                        return "Mensaje enviado a " + usuarioDestino;
                    } else {
                        return "Error: Formato incorrecto. Use: *MENSAJE @usuario \"contenido\"";
                    }
                } else {
                    return "Error: Formato incorrecto. Use: *MENSAJE @usuario \"contenido\"";
                }
            } else {
                return "Comando desconocido: " + tipoComando;
            }
        } else {
            return "Echo: " + mensajeCliente;
        }
    }

    private static void enviarMensaje(String remitente, String destinatario, String contenido) {
        PrintWriter destinoWriter = clientesActivos.get(destinatario);
        if (destinoWriter != null) {
            String mensaje = "[MENSAJE PRIVADO] De " + remitente + ": " + contenido;
            destinoWriter.println(mensaje);
            loggear("[" + obtenerHora() + "] [MENSAJE] De: " + remitente + " -> Para: " + destinatario + " | " + contenido);
            System.out.println("[" + obtenerHora() + "] [MENSAJE] De: " + remitente + " -> Para: " + destinatario + " | " + contenido);
        } else {
            // Si el destinatario no está conectado, informar al remitente
            PrintWriter remitenteWriter = clientesActivos.get(remitente);
            if (remitenteWriter != null) {
                remitenteWriter.println("Usuario '" + destinatario + "' no está conectado.");
            }
        }
    }

    private static void loggear(String mensaje) {
        if (logWriter != null) {
            logWriter.println("[" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) + "] " + mensaje);
        }
    }

    private static int contarVocales(String texto) {
        int contadorVocales = 0;
        String alfabetoVocales = "aeiouAEIOU";
        for (char caracterActual : texto.toCharArray()) {
            if (alfabetoVocales.indexOf(caracterActual) != -1) {
                contadorVocales++;
            }
        }
        return contadorVocales;
    }

    private static int contarConsonantes(String texto) {
        int contadorConsonantes = 0;
        String alfabetoConsonantes = "bcdfghjklmnpqrstvwxyzBCDFGHJKLMNPQRSTVWXYZ";
        for (char caracterActual : texto.toCharArray()) {
            if (alfabetoConsonantes.indexOf(caracterActual) != -1) {
                contadorConsonantes++;
            }
        }
        return contadorConsonantes;
    }

    private static String obtenerHora() {
        return LocalDateTime.now().format(formatoHora);
    }
}
