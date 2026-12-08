package com.ong.desktop.vistas;

import com.ong.desktop.modelos.*;
import com.ong.desktop.servicios.ApiServicio;
import com.ong.desktop.servicios.Notificaciones;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Popup;
import javafx.stage.Stage;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Consumer;

/** Panel inicial operativo: indicadores reales y accesos claros según perfil. */
public class PanelDashboard {
    private final ApiServicio api=new ApiServicio();
    private final Stage owner;
    private final Usuario usuario;
    private final Consumer<String> navegar;
    private final FlowPane indicadores=new FlowPane(12,12);
    private final Label actualizado=new Label("Cargando indicadores...");
    private final Button actualizar=new Button("Actualizar");
    private List<Notificaciones.Alerta> alertas=List.of();
    private Button botonAlertas;

    public PanelDashboard(Stage owner,Usuario usuario,Consumer<String> navegar){this.owner=owner;this.usuario=usuario;this.navegar=navegar;}
    public VBox construir(){
        VBox raiz=new VBox();raiz.setStyle(VistaUtil.FONDO);
        VBox contenido=new VBox(22);contenido.setPadding(new Insets(25));
        ScrollPane scroll=new ScrollPane(contenido);scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background-color:transparent;-fx-background:transparent;");
        VBox.setVgrow(scroll,Priority.ALWAYS);raiz.getChildren().add(scroll);
        Label titulo=new Label("Bienvenida, "+nombreUsuario());titulo.setStyle("-fx-font-size:26px;-fx-font-weight:bold;-fx-text-fill:#51233f;");
        Label subtitulo=new Label("Mujeres Celebran la Vida · Situación del inventario y operaciones diarias");
        subtitulo.setWrapText(true);subtitulo.setStyle("-fx-text-fill:#756573;");
        VBox nombres=new VBox(4,titulo,subtitulo);
        Region hueco=new Region();HBox.setHgrow(hueco,Priority.ALWAYS);
        botonAlertas=new Button("Alertas de inventario");botonAlertas.setOnAction(e->mostrarNotificaciones(botonAlertas));
        actualizar.setOnAction(e->cargar());
        FlowPane botones=new FlowPane(8,8,botonAlertas,actualizar);
        HBox cabecera=new HBox(14,nombres,hueco,botones);cabecera.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(nombres,Priority.ALWAYS);
        Label seccion=new Label("Resumen actualizado");seccion.setStyle("-fx-font-size:19px;-fx-font-weight:bold;-fx-text-fill:#51233f;");
        actualizado.setStyle("-fx-text-fill:#857183;");
        Label tituloAcciones=new Label("Operaciones frecuentes");tituloAcciones.setStyle("-fx-font-size:19px;-fx-font-weight:bold;-fx-text-fill:#51233f;");
        Label ayuda=new Label("Entrá directamente a la operación que necesitás. Las opciones de mantenimiento están separadas del trabajo cotidiano.");
        ayuda.setWrapText(true);ayuda.setStyle("-fx-text-fill:#756573;");
        TilePane acciones=new TilePane();acciones.setHgap(12);acciones.setVgap(12);acciones.setPrefTileWidth(242);acciones.setPrefTileHeight(110);
        if(esAdministrador()||esResponsable())acciones.getChildren().add(accion("Recibir donación","Registrar nuevos artículos y su procedencia","donacion_nueva"));
        acciones.getChildren().add(accion("Consultar inventario","Ver existencias, ubicaciones e historial","articulos"));
        if(esAdministrador()||esResponsable())acciones.getChildren().add(accion("Nuevo artículo","Código, categoría, fotografía y cantidad","articulo_nuevo"));
        if(!esConsulta())acciones.getChildren().add(accion("Nuevo préstamo","Registrar responsable y fecha de retorno","prestamo_nuevo"));
        if(!esConsulta())acciones.getChildren().add(accion("Registrar devolución","Volver al módulo de préstamos","prestamos"));
        if(!esConsulta())acciones.getChildren().add(accion("Entrega definitiva","Descontar unidades con trazabilidad","entrega_nueva"));
        if(!esConsulta())acciones.getChildren().add(accion("Nueva reserva","Apartar unidades de stock disponible","reserva_nueva"));
        acciones.getChildren().add(accion("Historial por fechas","Elegir un día o un intervalo","historial"));
        acciones.getChildren().add(accion("Informes visuales","Gráficos, filtros y exportación","reportes"));
        if(esAdministrador()||esResponsable())acciones.getChildren().add(accion("Administración","Gestionar terceros, usuarios y ubicaciones","administracion"));
        contenido.getChildren().addAll(cabecera,seccion,actualizado,indicadores,tituloAcciones,ayuda,acciones);
        cargar();return raiz;
    }
    private boolean esConsulta(){return "CONSULTA".equalsIgnoreCase(usuario==null?null:usuario.getRol());}
    private boolean esAdministrador(){return "ADMINISTRADOR".equalsIgnoreCase(usuario==null?null:usuario.getRol());}
    private boolean esResponsable(){return "RESPONSABLE_INVENTARIO".equalsIgnoreCase(usuario==null?null:usuario.getRol());}
    private String nombreUsuario(){return usuario==null||usuario.getNombre()==null||usuario.getNombre().isBlank()?"equipo de la ONG":usuario.getNombre();}
    private VBox accion(String titulo,String detalle,String destino){
        Label t=new Label(titulo);t.setWrapText(true);t.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:#662548;");
        Label d=new Label(detalle);d.setWrapText(true);d.setStyle("-fx-text-fill:#7e6c76;-fx-font-size:12px;");
        VBox c=new VBox(9,t,d);c.setPadding(new Insets(17));c.setStyle(VistaUtil.TARJETA+"-fx-cursor:hand;");
        c.setOnMouseEntered(e->c.setStyle("-fx-background-color:#fff3f9;-fx-border-color:#d63384;-fx-background-radius:14;-fx-border-radius:14;-fx-cursor:hand;"));
        c.setOnMouseExited(e->c.setStyle(VistaUtil.TARJETA+"-fx-cursor:hand;"));
        c.setOnMouseClicked(e->navegar.accept(destino));return c;
    }
    private static class Estado{
        List<Articulo> articulos;List<Map<String,Object>> stock;int donaciones;int entregas;
        List<Prestamo> prestamos;
    }
    private void cargar(){
        actualizar.setDisable(true);actualizado.setText("Sincronizando información con el servidor...");
        Task<Estado> tarea=new Task<>(){@Override protected Estado call() throws Exception{
            Estado s=new Estado();s.articulos=api.listarArticulos();s.stock=api.listarStock();s.prestamos=api.listarPrestamos();
            s.donaciones=api.listarDonaciones().size();s.entregas=api.listarEntregas().size();return s;
        }};
        tarea.setOnSucceeded(e->{actualizar.setDisable(false);Estado s=tarea.getValue();
            int disp=stock(s.stock,"DISPONIBLE"),res=stock(s.stock,"RESERVADO"),pres=stock(s.stock,"PRESTADO"),rep=stock(s.stock,"REPARACION");
            int vencidos=(int)s.prestamos.stream().filter(p->{int pendiente=p.getCantidadPendiente()==null?(p.getFechaRealDevolucion()==null?1:0):p.getCantidadPendiente();return pendiente>0&&!"ANULADO".equals(p.getEstado())&&!"DEVUELTO".equals(p.getEstado())&&p.getFechaPrevistaDevolucion()!=null&&p.getFechaPrevistaDevolucion().isBefore(LocalDate.now());}).count();
            alertas=Notificaciones.calcular(s.articulos);
            indicadores.getChildren().setAll(
                indicador("Artículos registrados",""+s.articulos.size(),"Inventario"),
                indicador("Unidades disponibles",""+disp,"articulos"),
                indicador("Unidades prestadas",""+pres,"prestamos"),
                indicador("Unidades reservadas",""+res,"reservas"),
                indicador("En reparación",""+rep,"articulos"),
                indicador("Préstamos vencidos",""+vencidos,"prestamos"),
                indicador("Donaciones recibidas",""+s.donaciones,"donaciones"),
                indicador("Entregas realizadas",""+s.entregas,"entregas"),
                indicador("Alertas de stock",""+alertas.size(),"articulos")
            );
            botonAlertas.setText("Alertas ("+alertas.size()+")");
            actualizado.setText("Indicadores calculados con datos actuales de PostgreSQL. Seleccioná una tarjeta para abrir el módulo.");
        });
        tarea.setOnFailed(e->{actualizar.setDisable(false);actualizado.setText("No se pudo consultar la API.");VistaUtil.error("No se pudieron actualizar los indicadores",new Exception(tarea.getException()));});
        Thread hilo=new Thread(tarea,"ong-panel");hilo.setDaemon(true);hilo.start();
    }
    private VBox indicador(String titulo,String numero,String destino){
        VBox c=VistaUtil.tarjeta(titulo,numero,"Abrir módulo");
        c.setOnMouseClicked(e->navegar.accept(destino.equals("Inventario")?"articulos":destino));
        c.setStyle(VistaUtil.TARJETA+"-fx-cursor:hand;");return c;
    }
    private int stock(List<Map<String,Object>> datos,String tipo){
        return datos.stream().filter(m->tipo.equalsIgnoreCase(Objects.toString(m.get("estado"),""))).mapToInt(m->m.get("cantidad") instanceof Number n?Math.max(0,n.intValue()):0).sum();
    }
    private void mostrarNotificaciones(Node ancla){
        Popup popup=new Popup();popup.setAutoHide(true);
        VBox lista=new VBox(10);lista.setPadding(new Insets(15));lista.setPrefWidth(380);lista.setMaxHeight(460);lista.setStyle(VistaUtil.TARJETA+"-fx-effect:dropshadow(gaussian,rgba(0,0,0,.2),14,0,0,4);");
        Label titulo=new Label("Alertas de stock mínimo");titulo.setStyle("-fx-font-weight:bold;-fx-font-size:16px;");lista.getChildren().add(titulo);
        if(alertas.isEmpty())lista.getChildren().add(new Label("No hay alertas pendientes."));
        else for(var a:alertas){Label t=new Label(a.icono+" "+a.titulo);t.setStyle("-fx-font-weight:bold;");Label d=new Label(a.detalle);d.setWrapText(true);lista.getChildren().add(new VBox(3,t,d));}
        ScrollPane sc=new ScrollPane(lista);sc.setFitToWidth(true);sc.setPrefSize(400,Math.min(460,100+alertas.size()*64));
        popup.getContent().add(sc);
        javafx.geometry.Bounds b=ancla.localToScreen(ancla.getBoundsInLocal());if(b!=null)popup.show(ancla,b.getMinX(),b.getMaxY()+5);
    }
}
