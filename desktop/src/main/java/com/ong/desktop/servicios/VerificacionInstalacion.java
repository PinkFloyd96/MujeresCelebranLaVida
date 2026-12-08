package com.ong.desktop.servicios;

import com.ong.desktop.modelos.*;
import java.time.*;
import java.nio.file.*;
import java.util.*;
import java.net.URI;
import java.net.http.*;

/** Prueba de aceptación con una base temporal. Nunca ejecutar contra datos de trabajo. */
public final class VerificacionInstalacion {
    private static void verificar(boolean correcto,String mensaje) {
        if(!correcto) throw new IllegalStateException("Prueba fallida: "+mensaje);
        System.out.println("OK: "+mensaje);
    }
    private static Articulo articulo(ApiServicio api,int id)throws Exception {
        return api.listarArticulos().stream().filter(a->Objects.equals(a.getIdArticulo(),id)).findFirst().orElseThrow();
    }
    private static void saldo(ApiServicio api,int id,String estado,int esperado)throws Exception {
        verificar(articulo(api,id).getStockPorEstado().getOrDefault(estado,0)==esperado,estado+" = "+esperado);
    }
    private static Reserva reserva(ApiServicio api,Usuario usuario,Entidad tercero,Articulo a,int q)throws Exception {
        Reserva r=new Reserva();r.setResponsable(usuario);r.setReceptor(tercero);r.setArticulo(a);r.setCantidad(q);r.setEstado("PENDIENTE");r.setFechaPrevistaEntrega(LocalDate.now().plusDays(2));return api.crearReserva(r);
    }
    private static Usuario usuario(String identificador,String clave,String rol){Usuario u=new Usuario();u.setNombre("Prueba");u.setApellido("Temporal");u.setUsername(identificador);u.setPasswordHash(clave);u.setRol(rol);u.setActivo(true);return u;}
    private static void fechas()throws Exception {
        var mapper=ContratoJson.crear();
        var p=mapper.readValue("{\"fechaPrestamo\":\"2026-11-18\",\"fechaPrevistaDevolucion\":\"2026-11-25\",\"fechaRealDevolucion\":\"2026-11-20T12:30:20\"}",Prestamo.class);
        verificar(p.getFechaPrestamo().equals(LocalDate.of(2026,11,18).atStartOfDay()),"Préstamo: fecha sin hora");
        verificar(p.getFechaPrevistaDevolucion().equals(LocalDate.of(2026,11,25)),"Préstamo: vencimiento");
        verificar(p.getFechaRealDevolucion().equals(LocalDateTime.of(2026,11,20,12,30,20)),"Devolución: fecha y hora");
        verificar(mapper.readValue("{\"fechaRecepcion\":\"2026-11-18\"}",DonacionRecepcion.class).getFechaRecepcion()!=null,"Donaciones: fecha");
        verificar(mapper.readValue("{\"fechaEntrega\":\"2026-11-18\"}",EntregaDefinitiva.class).getFechaEntrega()!=null,"Entregas: fecha");
        verificar(mapper.readValue("{\"fechaReserva\":\"2026-11-18T00:00:00\",\"fechaPrevistaEntrega\":\"2026-11-25\"}",Reserva.class).getFechaPrevistaEntrega()!=null,"Reservas: fecha");
        verificar(mapper.readValue("{\"fechaRegistro\":\"2026-11-18T16:05:10.123456\"}",HistorialMovimiento.class).getFechaRegistro().getNano()==123456000,"Historial: fecha con fracción");
    }
    public static void main(String[] args)throws Exception {
        fechas();
        if(args.length==1 && args[0].equals("--fechas"))return;
        if(args.length==1 && args[0].equals("--lectura")) {
            var api=new ApiServicio(); var u=api.login(System.getenv("MCV_VALIDATION_USER"),System.getenv("MCV_VALIDATION_PASSWORD"));
            verificar(u.getIdUsuario()!=null,"Inicio de sesión en base de trabajo");
            System.out.println("Artículos: "+api.listarArticulos().size());
            System.out.println("Stock: "+api.listarStock().size());
            System.out.println("Categorías: "+api.listarCategorias().size());
            System.out.println("Ubicaciones: "+api.listarUbicaciones().size());
            System.out.println("Terceros: "+api.listarEntidades().size());
            System.out.println("Usuarios: "+api.listarUsuarios().size());
            System.out.println("Donaciones: "+api.listarDonaciones().size());
            System.out.println("Préstamos: "+api.listarPrestamos().size());
            System.out.println("Entregas: "+api.listarEntregas().size());
            System.out.println("Reservas: "+api.listarReservas().size());
            System.out.println("Historial: "+api.listarHistorial().size());
            ApiServicio.cerrarSesion();return;
        }
        String clave=System.getenv("MCV_TEST_PASSWORD");
        String instancia=System.getenv("MCV_TEST_INSTANCE");
        String base=System.getenv("ONG_API_URL");
        if(clave==null||instancia==null||base==null||!base.equals("http://127.0.0.1:8080/api"))throw new IllegalStateException("La prueba requiere un servidor temporal identificado.");
        var http=HttpClient.newHttpClient();
        var salud=http.send(HttpRequest.newBuilder(URI.create(base+"/salud")).timeout(Duration.ofSeconds(10)).GET().build(),HttpResponse.BodyHandlers.ofString());
        verificar(salud.statusCode()==200&&ContratoJson.crear().readTree(salud.body()).path("instancia").asText().equals(instancia),"Servidor temporal identificado");
        var api=new ApiServicio();
        var admin=api.login("admin",clave);
        verificar("ADMINISTRADOR".equals(admin.getRol()),"Autenticación del administrador");
        verificar(api.listarArticulos().isEmpty()&&api.listarUsuarios().size()==1,"Base temporal vacía");
        Categoria cat=new Categoria();cat.setNombre("Muebles");cat=api.crearCategoria(cat);
        Ubicacion ubi=new Ubicacion();ubi.setNombre("Depósito de prueba");ubi=api.crearUbicacion(ubi);
        verificar(cat.getIdCategoria()!=null&&ubi.getIdUbicacion()!=null,"Alta de categoría y ubicación");
        Categoria electro=new Categoria();electro.setNombre("Electrodomésticos");electro=api.crearCategoria(electro);
        verificar("MU-0001".equals(api.sugerirCodigo(cat.getIdCategoria()))&&"EL-0001".equals(api.sugerirCodigo(electro.getIdCategoria())),"Correlativos independientes por categoría");
        Entidad sinDocumento=new Entidad();sinDocumento.setNombreCompleto("Sin documento");sinDocumento.setTipo("PERSONA");boolean faltaCI=false;try{api.crearEntidad(sinDocumento);}catch(IllegalStateException ex){faltaCI=true;}verificar(faltaCI,"Cédula obligatoria");
        Entidad tercero=new Entidad();tercero.setNombreCompleto("Persona ficticia");tercero.setTipo("PERSONA");tercero.setDocumentoIdentidad("12345678");tercero=api.crearEntidad(tercero);
        verificar(tercero.getIdEntidad()!=null,"Alta de tercero");
        Articulo a=new Articulo();a.setCodigoInventario(api.sugerirCodigo(cat.getIdCategoria()));a.setNombre("Artículo de prueba");a.setDescripcion("Artículo de prueba");a.setIdCategoria(cat.getIdCategoria());a.setIdUbicacion(ubi.getIdUbicacion());a.setTipoControl("CANTIDAD");a.setEstadoConservacion("BUENO");a.setEstadoActual("DISPONIBLE");a.setCantidad(20);a.setStockMinimo(2);a=api.crearArticulo(a);int id=a.getIdArticulo();
        verificar("MU-0002".equals(api.sugerirCodigo(cat.getIdCategoria()))&&"EL-0001".equals(api.sugerirCodigo(electro.getIdCategoria())),"Numeración avanza solo en la categoría utilizada");
        saldo(api,id,"DISPONIBLE",20);
        a.setDescripcion("Artículo de prueba editado");a.setNombre(a.getDescripcion());api.actualizarArticulo(id,a);
        verificar(articulo(api,id).getDescripcion().endsWith("editado"),"Edición de artículo");
        var lineaNueva=Map.<String,Object>of("codigoInventario",api.sugerirCodigo(cat.getIdCategoria()),"descripcion","Bien individual","idCategoria",cat.getIdCategoria(),"idUbicacion",ubi.getIdUbicacion(),"cantidad",1,"tipoControl","INDIVIDUAL","condicion","BUENO");
        api.crearDonacionCompleta(Map.of("idTercero",tercero.getIdEntidad(),"fechaDonacion",LocalDate.now().toString(),"articulos",List.of(Map.of("idArticulo",id,"cantidad",5,"condicion","BUENO"),lineaNueva)));
        saldo(api,id,"DISPONIBLE",25); verificar(api.listarArticulos().size()==2&&api.listarDonaciones().size()==1,"Donación con dos líneas, una individual");
        Prestamo p=new Prestamo();p.setArticulo(a);p.setReceptor(tercero);p.setResponsable(admin);p.setAutorizador(admin);p.setCantidad(10);p.setFechaPrevistaDevolucion(LocalDate.now().plusDays(7));p=api.crearPrestamo(p);int prestamo=p.getIdPrestamo();
        saldo(api,id,"DISPONIBLE",15);saldo(api,id,"PRESTADO",10);
        verificar(api.listarPrestamos().get(0).getFechaPrestamo()!=null,"Listado de préstamos con fecha");
        p.setCantidadADevolver(3);p.setEstadoDevolucion("BUENO");p.setResponsableRecepcionDevolucion(admin);api.registrarDevolucionCompleta(prestamo,p);
        verificar(api.listarPrestamos().get(0).getCantidadPendiente()==7,"Devolución parcial: 7 pendientes");saldo(api,id,"DISPONIBLE",18);
        p.setCantidadADevolver(2);p.setEstadoDevolucion("DETERIORADO");api.registrarDevolucionCompleta(prestamo,p);
        verificar(api.listarPrestamos().get(0).getCantidadPendiente()==5,"Segunda devolución parcial: 5 pendientes");saldo(api,id,"REPARACION",2);
        p.setCantidadADevolver(6);boolean rechazada=false;try{api.registrarDevolucionCompleta(prestamo,p);}catch(IllegalStateException e){rechazada=true;}verificar(rechazada,"Impide devolver más unidades que las pendientes");saldo(api,id,"PRESTADO",5);
        p.setCantidadADevolver(5);p.setEstadoDevolucion("BUENO");api.registrarDevolucionCompleta(prestamo,p);verificar("DEVUELTO".equals(api.listarPrestamos().get(0).getEstado()),"Cierre del préstamo");saldo(api,id,"DISPONIBLE",23);
        api.cambiarEstadoStock(id,2,"REPARACION","DISPONIBLE","Reparación terminada");saldo(api,id,"DISPONIBLE",25);
        Reserva r=reserva(api,admin,tercero,a,4);saldo(api,id,"RESERVADO",4);api.cancelarReserva(r.getIdReserva(),admin.getIdUsuario());saldo(api,id,"DISPONIBLE",25);
        r=reserva(api,admin,tercero,a,3);api.completarReserva(r.getIdReserva(),admin.getIdUsuario());saldo(api,id,"ENTREGADO",3);saldo(api,id,"DISPONIBLE",22);
        EntregaDefinitiva entrega=new EntregaDefinitiva();entrega.setArticulo(a);entrega.setReceptor(tercero);entrega.setResponsable(admin);entrega.setCantidad(2);api.crearEntrega(entrega);saldo(api,id,"DISPONIBLE",20);saldo(api,id,"ENTREGADO",5);
        entrega.setCantidad(999);rechazada=false;try{api.crearEntrega(entrega);}catch(IllegalStateException e){rechazada=true;}verificar(rechazada,"Impide entregar más que el stock");saldo(api,id,"DISPONIBLE",20);
        verificar(api.listarEntregas().size()==2&&api.listarReservas().size()==2&&api.listarHistorialPorArticulo(id).size()>=10&&!api.listarHistorial().isEmpty(),"Listados, historial y trazabilidad");
        var temporal=Files.createTempDirectory("mcv-verificacion-");
        try {
            var foto=temporal.resolve("foto.png");
            Files.write(foto,Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jG9sAAAAASUVORK5CYII="));
            api.guardarFotografiaArticulo(id,foto.toString());
            api.guardarFotografiaArticulo(id,foto.toString());
            verificar(api.fotografiasArticulo(id).size()==2,"Dos fotografías por artículo");
            verificar(api.historialTercero(tercero.getIdEntidad()).stream().anyMatch(m->"Préstamo".equals(m.get("tipo"))),"Historial por tercero");
            var url=articulo(api,id).getFotoUrl(); verificar(url!=null&&Arrays.equals(api.leerFotografia(url),Files.readAllBytes(foto)),"Fotografía opcional: subida y lectura autenticada");
            var filas=Collections.singletonList(new String[]{"Información de prueba", "Línea 1\nLínea 2 y descripción extensa ".repeat(15)});
            Exportador.exportarExcel(temporal.resolve("informe.xlsx").toString(),"Informe",new String[]{"Artículo","Detalle"},filas);
            Exportador.exportarPDF(temporal.resolve("informe.pdf").toString(),"Informe",new String[]{"Artículo","Detalle"},filas);
            verificar(Files.size(temporal.resolve("informe.xlsx"))>0&&Files.size(temporal.resolve("informe.pdf"))>0,"Exportaciones Excel y PDF");
        } finally {try(var archivos=Files.list(temporal)){for(Path f:archivos.toList())Files.deleteIfExists(f);}Files.deleteIfExists(temporal);}
        Usuario consulta=api.crearUsuario(usuario("consulta_prueba",clave,"CONSULTA"));verificar(consulta.getEmail()==null,"Creación de usuario sin correo");
        ApiServicio.cerrarSesion();api.login("consulta_prueba",clave);verificar(api.listarArticulos().size()==2,"Usuario de consulta puede leer");
        rechazada=false;try{api.crearCategoria(new Categoria());}catch(IllegalStateException e){rechazada=e.getMessage().contains("perfil");}verificar(rechazada,"Usuario de consulta no puede escribir");
        ApiServicio.cerrarSesion();
        System.out.println("VERIFICACION COMPLETA");
    }
}
