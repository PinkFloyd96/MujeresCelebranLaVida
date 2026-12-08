package com.ong.desktop.servicios;
import com.ong.desktop.modelos.Categoria;
import com.ong.desktop.modelos.Ubicacion;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ong.desktop.modelos.Articulo;
import com.ong.desktop.modelos.Usuario;
import com.ong.desktop.modelos.Entidad;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import com.ong.desktop.modelos.DonacionRecepcion;
import com.ong.desktop.modelos.Prestamo;
import com.ong.desktop.modelos.EntregaDefinitiva;
import com.ong.desktop.modelos.HistorialMovimiento;
import com.ong.desktop.modelos.Reserva;

public class ApiServicio {

    // Configurable para ejecutar el escritorio contra una API de la red local.
    // Ej.: $env:ONG_API_URL="http://192.168.1.20:8080/api"
    private static final String BASE_URL = OptionalApiUrl.obtener();
    private static volatile String token;
    private static volatile String rolActual="CONSULTA";
    public static boolean puedeEditarTerceros(){return java.util.Set.of("ADMINISTRADOR","RESPONSABLE_INVENTARIO").contains(rolActual); }
    private static HttpRequest.Builder solicitud() {
        HttpRequest.Builder b=HttpRequest.newBuilder().timeout(java.time.Duration.ofSeconds(30));
        if(token!=null) b.header("Authorization","Bearer "+token);
        return b;
    }
    public static void cerrarSesion() {
        String actual=token; token=null; rolActual="CONSULTA";
        if(actual!=null) try {
            HttpClient.newHttpClient().sendAsync(HttpRequest.newBuilder(URI.create(BASE_URL+"/auth/logout")).timeout(java.time.Duration.ofSeconds(3)).header("Authorization","Bearer "+actual).POST(HttpRequest.BodyPublishers.noBody()).build(),HttpResponse.BodyHandlers.discarding());
        } catch(Exception ignored) {}
    }
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    private static final class OptionalApiUrl {
        private static String obtener(){
            String url=System.getenv("ONG_API_URL");
            if(url==null||url.isBlank())return "http://127.0.0.1:8080/api";
            return url.strip().replaceAll("/+$","");
        }
    }
    public ApiServicio() {
        this.httpClient = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(8)).build();
        this.objectMapper = ContratoJson.crear();
    }

    private HttpResponse<String> enviar(HttpRequest request) throws Exception {
        HttpResponse<String> respuesta;
        try { respuesta = httpClient.send(request, HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8)); }
        catch (java.io.IOException e) {
            System.err.println("Conexión API: " + e);
            throw new IllegalStateException("No se pudo conectar con el sistema. Cerrá la aplicación y volvé a abrirla. Si estabas guardando, comprobá si la operación quedó registrada antes de repetirla.",e);
        }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException("Se interrumpió la comunicación con el sistema.",e); }
        int codigo = respuesta.statusCode();
        if (codigo < 200 || codigo >= 300) {
            String mensaje = switch(codigo) {
                case 400 -> "Revisá los datos ingresados.";
                case 401 -> request.uri().getPath().endsWith("/auth/login") ? "Usuario o contraseña incorrectos." : "La sesión venció. Cerrá sesión y volvé a ingresar.";
                case 403 -> "Tu perfil no permite esta operación.";
                case 404 -> "No se encontró el registro solicitado.";
                case 409 -> "La operación entra en conflicto con los datos registrados.";
                default -> "No se pudo completar la operación. Consultá al responsable del sistema.";
            };
            if (codigo == 400 || codigo == 409) try {
                var nodo = objectMapper.readTree(respuesta.body());
                String detalle = nodo.path("detail").asText(nodo.path("message").asText(""));
                if (!detalle.isBlank() && !detalle.equals("No message available") && detalle.length() < 400) mensaje = detalle;
            } catch(Exception ignorado) {}
            System.err.println("API " + codigo + " " + request.method() + " " + request.uri().getPath());
            throw new IllegalStateException(mensaje);
        }
        return respuesta;
    }

    public Articulo cambiarEstadoStock(int id, int cantidad, String origen, String destino, String motivo) throws Exception {
        String json = objectMapper.writeValueAsString(Map.of("cantidad", cantidad, "origen", origen, "destino", destino, "observaciones", motivo));
        HttpRequest req = solicitud().uri(URI.create(BASE_URL+"/articulos/"+id+"/estado-stock")).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return objectMapper.readValue(enviar(req).body(),Articulo.class);
    }
    public String sugerirCodigo(int categoria) throws Exception {
        return objectMapper.readTree(enviar(solicitud().uri(URI.create(BASE_URL+"/categorias/"+categoria+"/codigo-sugerido")).GET().build()).body()).path("codigo").asText();
    }
    public List<Map<String,Object>> historialTercero(int id) throws Exception { return consultarLista("/terceros/"+id+"/historial"); }
    public List<Map<String,Object>> fotografiasArticulo(int id) throws Exception { return consultarLista("/articulos/"+id+"/fotografias"); }
    private List<Map<String,Object>> consultarLista(String ruta) throws Exception {
        return objectMapper.readValue(enviar(solicitud().uri(URI.create(BASE_URL+ruta)).GET().build()).body(),new TypeReference<List<Map<String,Object>>>(){});
    }
    public byte[] leerFotografia(String ruta) throws Exception {
        if (ruta == null || !ruta.matches("/api/imagenes/articulos/[a-f0-9-]{36}\\.(jpg|png|webp)")) return null;
        HttpRequest req = solicitud().uri(URI.create(BASE_URL + ruta.substring(4))).GET().build();
        HttpResponse<byte[]> res = httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray());
        return res.statusCode() == 200 ? res.body() : null;
    }

    /** Cantidades reales por estado tal como las administra la tabla stock. */
    public List<Map<String,Object>> listarStock() throws Exception {
        HttpRequest request = solicitud().uri(URI.create(BASE_URL + "/stock")).GET().build();
        HttpResponse<String> response=enviar(request);
        if(response.statusCode()!=200) throw new RuntimeException("Error consultando stock: "+response.statusCode()+" - "+response.body());
        return objectMapper.readValue(response.body(),new TypeReference<List<Map<String,Object>>>(){});
    }

    public List<Articulo> listarArticulos() throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/articulos"))
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al listar. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), new TypeReference<List<Articulo>>() {});
    }

    public Articulo crearArticulo(Articulo articulo) throws Exception {
        String json = objectMapper.writeValueAsString(articulo);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/articulos"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new RuntimeException("Error al crear. Código: " + response.statusCode() + " - " + response.body());
        }
        return objectMapper.readValue(response.body(), Articulo.class);
    }

    public Articulo actualizarArticulo(Integer id, Articulo articulo) throws Exception {
        String json = objectMapper.writeValueAsString(articulo);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/articulos/" + id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al actualizar. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), Articulo.class);
    }

    public void borrarArticulo(Integer id) throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/articulos/" + id))
                .DELETE()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new RuntimeException("Error al borrar. Código: " + response.statusCode());
        }
    }
        // ============ CATEGORÍAS ============

    public List<Categoria> listarCategorias() throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/categorias"))
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al listar categorías. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), new TypeReference<List<Categoria>>() {});
    }

    public Categoria crearCategoria(Categoria categoria) throws Exception {
        String json = objectMapper.writeValueAsString(categoria);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/categorias"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new RuntimeException("Error al crear categoría. Código: " + response.statusCode() + " - " + response.body());
        }
        return objectMapper.readValue(response.body(), Categoria.class);
    }

    public Categoria actualizarCategoria(Integer id, Categoria categoria) throws Exception {
        String json = objectMapper.writeValueAsString(categoria);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/categorias/" + id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al actualizar categoría. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), Categoria.class);
    }

    public void borrarCategoria(Integer id) throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/categorias/" + id))
                .DELETE()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new RuntimeException("Error al borrar categoría. Código: " + response.statusCode());
        }
    }

    // ============ UBICACIONES ============

    public List<Ubicacion> listarUbicaciones() throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/ubicaciones"))
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al listar ubicaciones. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), new TypeReference<List<Ubicacion>>() {});
    }

    public Ubicacion crearUbicacion(Ubicacion ubicacion) throws Exception {
        String json = objectMapper.writeValueAsString(ubicacion);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/ubicaciones"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new RuntimeException("Error al crear ubicación. Código: " + response.statusCode() + " - " + response.body());
        }
        return objectMapper.readValue(response.body(), Ubicacion.class);
    }

    public Ubicacion actualizarUbicacion(Integer id, Ubicacion ubicacion) throws Exception {
        String json = objectMapper.writeValueAsString(ubicacion);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/ubicaciones/" + id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al actualizar ubicación. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), Ubicacion.class);
    }

    public void borrarUbicacion(Integer id) throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/ubicaciones/" + id))
                .DELETE()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new RuntimeException("Error al borrar ubicación. Código: " + response.statusCode());
        }
    }

        // ============ USUARIOS ============

    public List<Usuario> listarUsuarios() throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/usuarios"))
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al listar usuarios. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), new TypeReference<List<Usuario>>() {});
    }

    public Usuario crearUsuario(Usuario usuario) throws Exception {
        String json = objectMapper.writeValueAsString(usuario);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/usuarios"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new RuntimeException("Error al crear usuario. Código: " + response.statusCode() + " - " + response.body());
        }
        return objectMapper.readValue(response.body(), Usuario.class);
    }

    public Usuario actualizarUsuario(Integer id, Usuario usuario) throws Exception {
        String json = objectMapper.writeValueAsString(usuario);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/usuarios/" + id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al actualizar usuario. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), Usuario.class);
    }

    public void borrarUsuario(Integer id) throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/usuarios/" + id))
                .DELETE()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new RuntimeException("Error al borrar usuario. Código: " + response.statusCode());
        }
    }

    // ============ ENTIDADES ============

    public List<Entidad> listarEntidades() throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/entidades"))
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al listar entidades. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), new TypeReference<List<Entidad>>() {});
    }

    public Entidad crearEntidad(Entidad entidad) throws Exception {
        String json = objectMapper.writeValueAsString(entidad);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/entidades"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new RuntimeException("Error al crear entidad. Código: " + response.statusCode() + " - " + response.body());
        }
        return objectMapper.readValue(response.body(), Entidad.class);
    }

    public Entidad actualizarEntidad(Integer id, Entidad entidad) throws Exception {
        String json = objectMapper.writeValueAsString(entidad);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/entidades/" + id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al actualizar entidad. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), Entidad.class);
    }

    public void borrarEntidad(Integer id) throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/entidades/" + id))
                .DELETE()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new RuntimeException("Error al borrar entidad. Código: " + response.statusCode());
        }
    }
        // ============ DONACIONES ============

    public List<DonacionRecepcion> listarDonaciones() throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/donaciones"))
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al listar donaciones. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), new TypeReference<List<DonacionRecepcion>>() {});
    }

    public Map<String, Object> crearDonacionCompleta(Map<String, Object> datos) throws Exception {
        String json = objectMapper.writeValueAsString(datos);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/donaciones"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new RuntimeException("Error al registrar donación completa. Código: " + response.statusCode() + " - " + response.body());
        }
        return objectMapper.readValue(response.body(), new TypeReference<Map<String, Object>>() {});
    }

    public DonacionRecepcion crearDonacion(DonacionRecepcion donacion) throws Exception {
        String json = objectMapper.writeValueAsString(donacion);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/donaciones"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new RuntimeException("Error al crear donación. Código: " + response.statusCode() + " - " + response.body());
        }
        return objectMapper.readValue(response.body(), DonacionRecepcion.class);
    }

    public DonacionRecepcion actualizarDonacion(Integer id, DonacionRecepcion donacion) throws Exception {
        String json = objectMapper.writeValueAsString(donacion);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/donaciones/" + id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al actualizar donación. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), DonacionRecepcion.class);
    }

    public void borrarDonacion(Integer id) throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/donaciones/" + id))
                .DELETE()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new RuntimeException("Error al borrar donación. Código: " + response.statusCode());
        }
    }
        // ============ PRÉSTAMOS ============

    public List<Prestamo> listarPrestamos() throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/prestamos"))
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al listar préstamos. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), new TypeReference<List<Prestamo>>() {});
    }

    public Prestamo crearPrestamo(Prestamo prestamo) throws Exception {
        if (prestamo.getReceptor() == null || prestamo.getReceptor().getIdEntidad() == null ||
            prestamo.getArticulo() == null || prestamo.getArticulo().getIdArticulo() == null ||
            prestamo.getResponsable() == null || prestamo.getResponsable().getIdUsuario() == null ||
            prestamo.getAutorizador() == null || prestamo.getAutorizador().getIdUsuario() == null ||
            prestamo.getCantidad() == null || prestamo.getCantidad() < 1) {
            throw new IllegalArgumentException("Completá destinatario, artículo, cantidad, responsable y autorizador.");
        }
        Map<String,Object> payload = new java.util.LinkedHashMap<>();
        payload.put("receptor", Map.of("idEntidad", prestamo.getReceptor().getIdEntidad()));
        payload.put("articulo", Map.of("idArticulo", prestamo.getArticulo().getIdArticulo()));
        payload.put("cantidad", prestamo.getCantidad());
        payload.put("responsable", Map.of("idUsuario", prestamo.getResponsable().getIdUsuario()));
        payload.put("autorizador", Map.of("idUsuario", prestamo.getAutorizador().getIdUsuario()));
        if (prestamo.getFechaPrevistaDevolucion() != null) payload.put("fechaPrevistaDevolucion", prestamo.getFechaPrevistaDevolucion().toString());
        payload.put("observaciones", prestamo.getObservaciones());
        HttpRequest request = solicitud().uri(URI.create(BASE_URL + "/prestamos"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload))).build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201)
            throw new RuntimeException("Error al crear préstamo. Código: " + response.statusCode() + " - " + response.body());
        Map<String,Object> resultado = objectMapper.readValue(response.body(), new TypeReference<Map<String,Object>>() {});
        Object id = resultado.get("idPrestamo"); if (id instanceof Number n) prestamo.setIdPrestamo(n.intValue());
        return prestamo;
    }

    public Map<String,Object> registrarDevolucionCompleta(Integer id, Prestamo prestamo) throws Exception {
        Map<String,Object> payload = new java.util.LinkedHashMap<>();
        payload.put("cantidad", prestamo.getCantidadADevolver());
        payload.put("estadoDevolucion", prestamo.getEstadoDevolucion());
        payload.put("responsableRecepcionDevolucion", prestamo.getResponsableRecepcionDevolucion());
        payload.put("observaciones", prestamo.getObservaciones());
        String json = objectMapper.writeValueAsString(payload);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/prestamos/" + id + "/devolucion"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) throw new RuntimeException("Error al registrar la devolución. Código: " + response.statusCode() + " - " + response.body());
        return objectMapper.readValue(response.body(), new TypeReference<Map<String,Object>>() {});
    }

    public Prestamo actualizarPrestamo(Integer id, Prestamo prestamo) throws Exception {
        String json = objectMapper.writeValueAsString(prestamo);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/prestamos/" + id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al actualizar préstamo. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), Prestamo.class);
    }

    public void borrarPrestamo(Integer id) throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/prestamos/" + id))
                .DELETE()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new RuntimeException("Error al borrar préstamo. Código: " + response.statusCode());
        }
    }
        // ============ ENTREGAS ============

    public List<EntregaDefinitiva> listarEntregas() throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/entregas"))
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al listar entregas. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), new TypeReference<List<EntregaDefinitiva>>() {});
    }

    public EntregaDefinitiva crearEntrega(EntregaDefinitiva entrega) throws Exception {
        if (entrega.getReceptor() == null || entrega.getReceptor().getIdEntidad() == null ||
            entrega.getArticulo() == null || entrega.getArticulo().getIdArticulo() == null ||
            entrega.getResponsable() == null || entrega.getResponsable().getIdUsuario() == null ||
            entrega.getCantidad() == null || entrega.getCantidad() < 1) {
            throw new IllegalArgumentException("Completá receptor, artículo, cantidad y responsable.");
        }
        Map<String,Object> payload = new java.util.LinkedHashMap<>();
        payload.put("receptor", Map.of("idEntidad", entrega.getReceptor().getIdEntidad()));
        payload.put("articulo", Map.of("idArticulo", entrega.getArticulo().getIdArticulo()));
        payload.put("cantidad", entrega.getCantidad());
        payload.put("responsable", Map.of("idUsuario", entrega.getResponsable().getIdUsuario()));
        payload.put("motivoCampana", entrega.getMotivoCampana());
        payload.put("observaciones", entrega.getObservaciones());
        HttpRequest request = solicitud().uri(URI.create(BASE_URL + "/entregas"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload))).build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201)
            throw new RuntimeException("Error al crear entrega. Código: " + response.statusCode() + " - " + response.body());
        Map<String,Object> resultado = objectMapper.readValue(response.body(), new TypeReference<Map<String,Object>>() {});
        Object id = resultado.get("idEntrega"); if (id instanceof Number n) entrega.setIdEntrega(n.intValue());
        return entrega;
    }

    public EntregaDefinitiva actualizarEntrega(Integer id, EntregaDefinitiva entrega) throws Exception {
        String json = objectMapper.writeValueAsString(entrega);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/entregas/" + id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al actualizar entrega. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), EntregaDefinitiva.class);
    }

    public void borrarEntrega(Integer id) throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/entregas/" + id))
                .DELETE()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new RuntimeException("Error al borrar entrega. Código: " + response.statusCode());
        }
    }
        // ============ HISTORIAL ============

    public List<HistorialMovimiento> listarHistorial() throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/historial"))
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al listar historial. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), new TypeReference<List<HistorialMovimiento>>() {});
    }

    public List<HistorialMovimiento> listarHistorialPorArticulo(Integer idArticulo) throws Exception {
        HttpRequest request = solicitud().uri(URI.create(BASE_URL + "/articulos/" + idArticulo + "/historial")).GET().build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) throw new RuntimeException("Error al consultar el historial del artículo. Código: " + response.statusCode() + " - " + response.body());
        return objectMapper.readValue(response.body(), new TypeReference<List<HistorialMovimiento>>() {});
    }

    public HistorialMovimiento crearHistorial(HistorialMovimiento movimiento) throws Exception {
        String json = objectMapper.writeValueAsString(movimiento);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/historial"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new RuntimeException("Error al crear movimiento. Código: " + response.statusCode() + " - " + response.body());
        }
        return objectMapper.readValue(response.body(), HistorialMovimiento.class);
    }

    public HistorialMovimiento actualizarHistorial(Integer id, HistorialMovimiento movimiento) throws Exception {
        String json = objectMapper.writeValueAsString(movimiento);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/historial/" + id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al actualizar movimiento. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), HistorialMovimiento.class);
    }

    public void borrarHistorial(Integer id) throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/historial/" + id))
                .DELETE()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new RuntimeException("Error al borrar movimiento. Código: " + response.statusCode());
        }
    }
        // ============ LOGIN ============

    public Usuario login(String email, String password) throws Exception {
        // El identificador puede ser un usuario local; el correo es opcional.
        String json = objectMapper.writeValueAsString(Map.of("username", email, "password", password));

        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> response = enviar(request);

        if (response.statusCode() == 200) {
            token = objectMapper.readTree(response.body()).path("token").asText(null);
            if(token==null) throw new RuntimeException("La API no corresponde a esta versión.");
            Usuario u=objectMapper.readValue(response.body(), Usuario.class);rolActual=java.util.Objects.toString(u.getRol(),"CONSULTA");return u;
        } else if (response.statusCode() == 401) {
            throw new RuntimeException("Usuario o contraseña incorrectos");
        } else {
            throw new RuntimeException("Error al iniciar sesión. Código: " + response.statusCode());
        }
    }
        /**
     * Registra un movimiento en el historial.
     * @param idArticulo ID del artículo afectado
     * @param idUsuario ID del usuario que hizo la acción
     * @param tipoOperacion Texto corto: CREACION, PRESTAMO, DEVOLUCION, ENTREGA, EDICION, BAJA
     * @param estadoAnterior Estado anterior (puede ser null)
     * @param estadoNuevo Estado nuevo (puede ser null)
     * @param descripcion Descripción del movimiento
     */
    public void registrarMovimiento(Integer idArticulo, Integer idUsuario, String tipoOperacion,
                                     String estadoAnterior, String estadoNuevo, String descripcion) {
        try {
            // Construimos el JSON manualmente (más simple)
            StringBuilder json = new StringBuilder();
            json.append("{");
            json.append("\"articulo\":{\"idArticulo\":").append(idArticulo).append("},");
            json.append("\"usuario\":{\"idUsuario\":").append(idUsuario).append("},");
            json.append("\"tipoOperacion\":\"").append(tipoOperacion).append("\"");
            if (estadoAnterior != null) {
                json.append(",\"estadoAnterior\":\"").append(estadoAnterior).append("\"");
            }
            if (estadoNuevo != null) {
                json.append(",\"estadoNuevo\":\"").append(estadoNuevo).append("\"");
            }
            if (descripcion != null) {
                // Escapamos comillas para no romper el JSON
                String desc = descripcion.replace("\"", "\\\"");
                json.append(",\"descripcionMovimiento\":\"").append(desc).append("\"");
            }
            json.append("}");

            HttpRequest request = solicitud()
                    .uri(URI.create(BASE_URL + "/historial"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.toString()))
                    .build();

            HttpResponse<String> response = enviar(request);

            if (response.statusCode() != 200 && response.statusCode() != 201) {
                System.err.println("Aviso: no se pudo registrar movimiento. Código: " + response.statusCode());
            }
        } catch (Exception e) {
            // No lanzamos excepción para no romper el flujo principal
            System.err.println("Aviso: error al registrar movimiento: " + e.getMessage());
        }
    }
        // ============ RESERVAS ============

    public Map<String,Object> cancelarReserva(Integer id, Integer idUsuario) throws Exception {
        String json = objectMapper.writeValueAsString(Map.of("idUsuario", idUsuario));
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/reservas/" + id + "/cancelar"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) throw new RuntimeException("Error al cancelar reserva. Código: " + response.statusCode() + " - " + response.body());
        return objectMapper.readValue(response.body(), new TypeReference<Map<String,Object>>() {});
    }

    public Map<String,Object> completarReserva(Integer idReserva, Integer idUsuario) throws Exception {
        String json = objectMapper.writeValueAsString(Map.of("idUsuario", idUsuario));
        HttpRequest request = solicitud().uri(URI.create(BASE_URL + "/reservas/" + idReserva + "/completar"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json)).build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) throw new RuntimeException("Error al completar la reserva. Código: " + response.statusCode() + " - " + response.body());
        return objectMapper.readValue(response.body(), new TypeReference<Map<String,Object>>() {});
    }

    public List<Reserva> listarReservas() throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/reservas"))
                .GET()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al listar reservas. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), new TypeReference<List<Reserva>>() {});
    }

    public Reserva crearReserva(Reserva reserva) throws Exception {
        if (reserva.getReceptor() == null || reserva.getReceptor().getIdEntidad() == null ||
            reserva.getArticulo() == null || reserva.getArticulo().getIdArticulo() == null ||
            reserva.getResponsable() == null || reserva.getResponsable().getIdUsuario() == null ||
            reserva.getCantidad() == null || reserva.getCantidad() < 1) {
            throw new IllegalArgumentException("Completá destinatario, artículo, cantidad y responsable.");
        }
        Map<String,Object> payload = new java.util.LinkedHashMap<>();
        payload.put("receptor", Map.of("idEntidad", reserva.getReceptor().getIdEntidad()));
        payload.put("articulo", Map.of("idArticulo", reserva.getArticulo().getIdArticulo()));
        payload.put("cantidad", reserva.getCantidad());
        payload.put("responsable", Map.of("idUsuario", reserva.getResponsable().getIdUsuario()));
        payload.put("fechaPrevistaEntrega", reserva.getFechaPrevistaEntrega() == null ? null : reserva.getFechaPrevistaEntrega().toString());
        payload.put("estado", reserva.getEstado() == null ? "PENDIENTE" : reserva.getEstado());
        payload.put("observaciones", reserva.getObservaciones());
        HttpRequest request = solicitud().uri(URI.create(BASE_URL + "/reservas"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload))).build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201)
            throw new RuntimeException("Error al crear reserva. Código: " + response.statusCode() + " - " + response.body());
        Map<String,Object> resultado = objectMapper.readValue(response.body(), new TypeReference<Map<String,Object>>() {});
        Object id = resultado.get("idReserva"); if (id instanceof Number n) reserva.setIdReserva(n.intValue());
        return reserva;
    }

    public Reserva actualizarReserva(Integer id, Reserva reserva) throws Exception {
        String json = objectMapper.writeValueAsString(reserva);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/reservas/" + id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) {
            throw new RuntimeException("Error al actualizar reserva. Código: " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), Reserva.class);
    }

    public void borrarReserva(Integer id) throws Exception {
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/reservas/" + id))
                .DELETE()
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 204 && response.statusCode() != 200) {
            throw new RuntimeException("Error al borrar reserva. Código: " + response.statusCode());
        }
    }
        // ============ REGISTRO ============

    public Usuario registrar(Usuario nuevo) throws Exception {
        String json = objectMapper.writeValueAsString(nuevo);
        HttpRequest request = solicitud()
                .uri(URI.create(BASE_URL + "/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new RuntimeException("Error al registrar: " + response.body());
        }
        return objectMapper.readValue(response.body(), Usuario.class);
    }

    // ============ RECUPERAR CONTRASEÑA ============

    public Usuario buscarPorEmail(String email) throws Exception {
        List<Usuario> usuarios = listarUsuarios();
        return usuarios.stream()
                .filter(u -> u.getEmail() != null && u.getEmail().equalsIgnoreCase(email))
                .findFirst()
                .orElse(null);
    }

    public void cambiarPassword(Integer idUsuario, String nuevaPassword) throws Exception {
        Usuario u = new Usuario();
        // Cargar todos los datos del usuario
        List<Usuario> usuarios = listarUsuarios();
        Usuario existente = usuarios.stream()
                .filter(x -> x.getIdUsuario().equals(idUsuario))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
        existente.setPasswordHash(nuevaPassword);
        actualizarUsuario(idUsuario, existente);
    }

    public void guardarFotografiaArticulo(Integer idArticulo, String ruta) throws Exception {
        byte[] bytes=java.nio.file.Files.readAllBytes(java.nio.file.Path.of(ruta));
        if(bytes.length>4*1024*1024) throw new IllegalArgumentException("La fotografía debe pesar hasta 4 MB.");
        String json = objectMapper.writeValueAsString(Map.of("base64", java.util.Base64.getEncoder().encodeToString(bytes)));
        HttpRequest request = solicitud().uri(URI.create(BASE_URL + "/articulos/" + idArticulo + "/fotografia/archivo"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json)).build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 201) throw new RuntimeException("No se pudo guardar la fotografía: " + response.body());
    }

    public List<HistorialMovimiento> listarHistorialArticulo(Integer idArticulo) throws Exception {
        HttpRequest request = solicitud().uri(URI.create(BASE_URL + "/articulos/" + idArticulo + "/historial")).GET().build();
        HttpResponse<String> response = enviar(request);
        if (response.statusCode() != 200) throw new RuntimeException("No se pudo cargar el historial del artículo: " + response.body());
        return objectMapper.readValue(response.body(), new TypeReference<List<HistorialMovimiento>>() {});
    }
}
