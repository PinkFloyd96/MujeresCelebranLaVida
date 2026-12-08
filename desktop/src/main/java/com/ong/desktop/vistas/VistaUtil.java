package com.ong.desktop.vistas;

import com.ong.desktop.modelos.Articulo;
import com.ong.desktop.modelos.HistorialMovimiento;
import com.ong.desktop.servicios.ApiServicio;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Componentes pequeños reutilizados por historial, informes y fichas. */
public final class VistaUtil {
    private VistaUtil() {}
    public static final String FONDO = "-fx-background-color:#fbf8fb;";
    public static final String TARJETA = "-fx-background-color:white;-fx-background-radius:14;-fx-border-color:#ecdfeb;-fx-border-radius:14;";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm", new Locale("es", "UY"));
    public static String fecha(LocalDateTime fecha) { return fecha == null ? "—" : FECHA.format(fecha); }
    public static String texto(String s) { return s == null || s.isBlank() ? "—" : s; }
    public static int cantidad(Integer n) { return n == null ? 0 : n; }
    public static String tipo(String t) {
        if (t == null) return "Movimiento";
        return switch (t.toUpperCase(Locale.ROOT)) {
            case "INGRESO_DONACION" -> "Ingreso por donación";
            case "SALIDA_PRESTAMO", "PRESTAMO" -> "Préstamo";
            case "DEVOLUCION" -> "Devolución";
            case "ENTREGA_DEFINITIVA" -> "Entrega definitiva";
            case "RESERVA" -> "Reserva";
            case "AJUSTE", "AJUSTE_STOCK" -> "Ajuste de stock";
            case "ENTRADA_REPARACION" -> "En reparación";
            case "SALIDA_REPARACION" -> "Sale de reparación";
            default -> t.replace('_',' ');
        };
    }
    public static VBox tarjeta(String titulo, String dato, String aclaracion) {
        Label t = new Label(titulo); t.setStyle("-fx-text-fill:#765b6e;-fx-font-size:12px;");
        Label d = new Label(dato); d.setStyle("-fx-text-fill:#79264f;-fx-font-size:26px;-fx-font-weight:bold;");
        Label a = new Label(aclaracion); a.setWrapText(true); a.setStyle("-fx-text-fill:#554650;-fx-font-size:11px;");
        VBox tarjeta = new VBox(6,t,d,a); tarjeta.setPadding(new javafx.geometry.Insets(16));
        tarjeta.setMinWidth(178); tarjeta.setPrefWidth(220); tarjeta.setStyle(TARJETA);
        return tarjeta;
    }
    public static String mensajeError(Throwable ex) {
        if (ex == null) return "Ocurrió un problema inesperado.";
        ex.printStackTrace(System.err);
        if (ex instanceof com.fasterxml.jackson.core.JsonProcessingException) return "No se pudieron interpretar los datos del sistema. Consultá al responsable técnico.";
        if (ex instanceof java.io.IOException) return "No se pudo completar la comunicación o acceder al archivo.";
        String mensaje = ex.getMessage();
        if (mensaje == null || mensaje.isBlank()) return "No se pudo completar la operación. Consultá al responsable técnico.";
        return mensaje;
    }
    public static void error(String titulo, Exception ex) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Mujeres Celebran la Vida"); alert.setHeaderText(titulo);
        alert.setContentText(mensajeError(ex));
        alert.getDialogPane().setMinWidth(450); alert.showAndWait();
    }
    /** Navega a la ficha real, no al JSON parcial del historial. */
    public static void abrirArticulo(Stage owner, ApiServicio api, Integer id, String rol) {
        if (id == null) return;
        try {
            Articulo articulo = api.listarArticulos().stream()
                .filter(a -> id.equals(a.getIdArticulo())).findFirst().orElse(null);
            if (articulo == null) {
                new Alert(Alert.AlertType.INFORMATION, "El artículo ya no está disponible en el inventario.").showAndWait();
                return;
            }
            Stage ventana = new Stage();
            ventana.initOwner(owner); ventana.initModality(Modality.WINDOW_MODAL);
            ventana.setTitle("Artículo · " + texto(articulo.getCodigoInventario()));
            VBox detalle = new PanelDetalleArticulo(ventana, articulo, rol, ventana::close).construir();
            Scene escena = new Scene(detalle, 1020, 700);
            try { escena.getStylesheets().add(VistaUtil.class.getResource("/estilos.css").toExternalForm()); } catch(Exception ignored) {}
            ventana.setScene(escena); ventana.setMinWidth(760); ventana.setMinHeight(580);
            ventana.showAndWait();
        } catch (Exception ex) { error("No se pudo abrir la ficha del artículo", ex); }
    }
    public static void abrirMovimientos(Stage owner, List<HistorialMovimiento> datos, String titulo) {
        Dialog<Void> dialogo = new Dialog<>();
        dialogo.initOwner(owner); dialogo.setTitle(titulo);
        dialogo.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        TableView<HistorialMovimiento> tabla = new TableView<>(); tabla.setItems(javafx.collections.FXCollections.observableArrayList(datos));
        TableColumn<HistorialMovimiento,String> fecha = new TableColumn<>("Fecha");
        fecha.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(fecha(c.getValue().getFechaRegistro()))); fecha.setPrefWidth(155);
        TableColumn<HistorialMovimiento,String> tipo = new TableColumn<>("Movimiento");
        tipo.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(tipo(c.getValue().getTipoOperacion()))); tipo.setPrefWidth(155);
        TableColumn<HistorialMovimiento,String> cantidad = new TableColumn<>("Unidades");
        cantidad.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(""+VistaUtil.cantidad(c.getValue().getCantidad()))); cantidad.setPrefWidth(90);
        TableColumn<HistorialMovimiento,String> detalle = new TableColumn<>("Detalle");
        detalle.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(texto(c.getValue().getDescripcionMovimiento()))); detalle.setPrefWidth(350);
        tabla.getColumns().addAll(fecha,tipo,cantidad,detalle); tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tabla.setPlaceholder(new Label("No hay movimientos registrados para este artículo."));
        dialogo.getDialogPane().setContent(tabla); dialogo.getDialogPane().setPrefSize(820,500); dialogo.showAndWait();
    }
}
