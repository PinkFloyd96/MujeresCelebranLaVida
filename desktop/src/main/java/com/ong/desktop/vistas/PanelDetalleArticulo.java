package com.ong.desktop.vistas;

import com.ong.desktop.modelos.Articulo;
import com.ong.desktop.modelos.HistorialMovimiento;
import com.ong.desktop.servicios.ApiServicio;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.io.File;

public class PanelDetalleArticulo {

    public interface AlVolver {
        void volver();
    }

    private final javafx.stage.Stage owner;
    private final Articulo articulo;
    private final String rol;
    private final AlVolver alVolver;
    private final ApiServicio api = new ApiServicio();

    public PanelDetalleArticulo(javafx.stage.Stage owner, Articulo articulo, String rol, AlVolver alVolver) {
        this.owner = owner;
        this.articulo = articulo;
        this.rol = rol;
        this.alVolver = alVolver;
    }

    public VBox construir() {
        VBox panel = new VBox(20);
        panel.setPadding(new Insets(25));
        panel.setStyle("-fx-background-color: #fdf6fa;");

        // ===== Header =====
        HBox header = new HBox(15);
        header.setAlignment(Pos.CENTER_LEFT);

        Button btnVolver = new Button("↩ Volver");
        btnVolver.setStyle(
                "-fx-background-color: transparent; -fx-text-fill: #d63384;" +
                "-fx-border-color: #d63384; -fx-border-width: 1px;" +
                "-fx-background-radius: 8px; -fx-border-radius: 8px; -fx-cursor: hand;"
        );
        btnVolver.setOnAction(e -> alVolver.volver());

        Label lblTitulo = new Label("Detalle del Artículo");
        lblTitulo.setFont(Font.font("System", FontWeight.BOLD, 20));
        lblTitulo.setStyle("-fx-text-fill: #212529;");

        header.getChildren().addAll(btnVolver, lblTitulo);

        HBox tarjeta = new HBox(25);
        tarjeta.setPadding(new Insets(20));
        tarjeta.setStyle(
                "-fx-background-color: white;" +
                "-fx-background-radius: 12px;" +
                "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08), 10, 0, 0, 3);"
        );
        tarjeta.setAlignment(Pos.CENTER_LEFT);
        tarjeta.setFillHeight(true);

        // Imagen
        StackPane imagenPane = new StackPane();
        imagenPane.setPrefSize(200, 200);
        imagenPane.setMinSize(200, 200);
        imagenPane.setMaxSize(200, 200);
        imagenPane.setStyle(
                "-fx-background-color: #f8c8e0;" +
                "-fx-background-radius: 12px;"
        );

        ImageView iv = new ImageView();
        iv.setFitWidth(180);
        iv.setFitHeight(180);
        iv.setPreserveRatio(true);

        boolean imagenCargada = false;
        if (articulo.getFotoUrl() != null) {
            try {
                byte[] bytes = api.leerFotografia(articulo.getFotoUrl());
                if (bytes != null) {
                    Image imagen = new Image(new java.io.ByteArrayInputStream(bytes));
                    if (!imagen.isError()) { iv.setImage(imagen); imagenCargada = true; }
                }
            } catch (Exception ex) { System.err.println("No se pudo leer la fotografía: " + ex); }
        }
        if (!imagenCargada && articulo.getRutaFoto() != null && !articulo.getRutaFoto().isEmpty()) {
            try {
                File f = new File(articulo.getRutaFoto());
                if (f.exists()) {
                    Image imagen = new Image(f.toURI().toString());
                    if (!imagen.isError()) { iv.setImage(imagen); imagenCargada = true; }
                }
            } catch (Exception ex) {
            }
        }

        if (imagenCargada) {
            imagenPane.getChildren().add(iv);
        } else {
            Label noImage = new Label("📦");
            noImage.setStyle("-fx-font-size: 80px;");
            imagenPane.getChildren().add(noImage);
        }

        // Info del artículo
        VBox info = new VBox(8);
        HBox.setHgrow(info, Priority.ALWAYS);

        Label lblNombre = new Label(articulo.getNombre() != null ? articulo.getNombre() : "(Sin nombre)");
        lblNombre.setFont(Font.font("System", FontWeight.BOLD, 22));
        lblNombre.setStyle("-fx-text-fill: #d63384;");
        lblNombre.setWrapText(true);

        Label lblCodigo = new Label("📦 Código: " + (articulo.getCodigoInventario() != null ? articulo.getCodigoInventario() : "—"));
        lblCodigo.setStyle("-fx-font-size: 13px; -fx-text-fill: #46505a;");

        Label lblEstado = new Label("✅ Estado: " + (articulo.getEstadoActual() != null ? articulo.getEstadoActual() : "—"));
        lblEstado.setStyle("-fx-font-size: 13px; -fx-text-fill: #46505a;");

        Label lblConservacion = new Label("🔧 Conservación: " + (articulo.getEstadoConservacion() != null ? articulo.getEstadoConservacion() : "—"));
        lblConservacion.setStyle("-fx-font-size: 13px; -fx-text-fill: #46505a;");

        Label lblCantidad = new Label("🔢 Stock activo: " + (articulo.getCantidad() != null ? articulo.getCantidad() : 0)
                + " · Disponible: " + (articulo.getCantidadDisponible() != null ? articulo.getCantidadDisponible() : 0));
        lblCantidad.setStyle("-fx-font-size: 13px; -fx-text-fill: #46505a;");

        info.getChildren().addAll(lblNombre, lblCodigo, lblEstado, lblConservacion, lblCantidad);
        if (!articulo.getStockPorEstado().isEmpty()) {
            Label desglose = new Label(articulo.getStockPorEstado().entrySet().stream().filter(x->x.getValue()>0).map(x->x.getKey()+": "+x.getValue()).collect(java.util.stream.Collectors.joining(" · ")));
            desglose.setWrapText(true); info.getChildren().add(desglose);
        }

        tarjeta.getChildren().addAll(imagenPane, info);

        // ===== Información detallada =====
        Label lblInfoTitulo = new Label("INFORMACIÓN SOBRE EL PRODUCTO");
        lblInfoTitulo.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #46505a;");

        GridPane gridInfo = new GridPane();
        gridInfo.setHgap(18);
        gridInfo.setVgap(11);
        gridInfo.setPadding(new Insets(18));
        gridInfo.setMaxWidth(Double.MAX_VALUE);
        gridInfo.setStyle(VistaUtil.TARJETA);
        ColumnConstraints etiqueta = new ColumnConstraints(135);
        ColumnConstraints valor = new ColumnConstraints(); valor.setHgrow(Priority.ALWAYS); valor.setFillWidth(true);
        gridInfo.getColumnConstraints().addAll(etiqueta,valor);
        String[][] informacion = {
            {"Código",articulo.getCodigoInventario()}, {"Marca / modelo",articulo.getMarcaModelo()},
            {"Número de serie",articulo.getNumeroSerie()}, {"Procedencia",articulo.getProcedencia()},
            {"Color",articulo.getColor()}, {"Tamaño",articulo.getTamano()},
            {"Tipo de control",articulo.getTipoControl()}, {"Observaciones",articulo.getObservaciones()}
        };
        for (int i=0;i<informacion.length;i++) {
            Label dato = crearValor(informacion[i][1]);dato.setWrapText(true);dato.setMaxWidth(Double.MAX_VALUE);
            gridInfo.add(crearLabel(informacion[i][0]),0,i);
            gridInfo.add(dato,1,i);
        }

        Label lblAcciones = new Label("¿Qué deseas hacer con este producto?");
        lblAcciones.setStyle("-fx-font-size: 13px; -fx-text-fill: #46505a;");

        Button btnPrestamo = crearBotonAccion("🔄 Préstamo", "#17a2b8");
        Button btnEntrega = crearBotonAccion("📤 Entrega Definitiva", "#d63384");
        Button btnReserva = crearBotonAccion("📌 Reservar unidades", "#8e44ad");
        Button btnHistorial = crearBotonAccion("📜 Ver Historial", "#6f42c1");
        Button btnEditar = crearBotonAccion("✏ Editar Información", "#28a745");
        Button btnEliminar = crearBotonAccion("🗑 Eliminar Registro", "#dc3545");

        if ("CONSULTA".equals(rol)) {
            btnPrestamo.setVisible(false);
            btnPrestamo.setManaged(false);
            btnEntrega.setVisible(false);
            btnEntrega.setManaged(false);
            btnReserva.setVisible(false);
            btnReserva.setManaged(false);
            btnEditar.setVisible(false);
            btnEditar.setManaged(false);
            btnEliminar.setVisible(false);
            btnEliminar.setManaged(false);
        }

        if (!java.util.Set.of("ADMINISTRADOR","RESPONSABLE_INVENTARIO").contains(rol)) { btnEditar.setVisible(false); btnEditar.setManaged(false); btnEliminar.setVisible(false); btnEliminar.setManaged(false); }
        btnPrestamo.setOnAction(e -> FormularioPrestamo.mostrar(owner, null, articulo, prestamo -> {
            try {
                api.crearPrestamo(prestamo);
                mostrarAlerta("Préstamo creado exitosamente");
                alVolver.volver();
            } catch (Exception ex) {
                throw new IllegalStateException(VistaUtil.mensajeError(ex), ex);
            }
        }));

        btnEntrega.setOnAction(e -> FormularioEntrega.mostrar(owner, null, articulo, entrega -> {
            try {
                api.crearEntrega(entrega);
                mostrarAlerta("Entrega creada exitosamente");
                alVolver.volver();
            } catch (Exception ex) {
                throw new IllegalStateException(VistaUtil.mensajeError(ex), ex);
            }
        }));

        btnReserva.setOnAction(e -> FormularioReserva.mostrar(owner, null, articulo, reserva -> {
            try {
                api.crearReserva(reserva);
                mostrarAlerta("Reserva registrada. Las unidades quedaron apartadas y ya no aparecen como disponibles.");
                alVolver.volver();
            } catch (Exception ex) {
                throw new IllegalStateException(VistaUtil.mensajeError(ex), ex);
            }
        }));

        Button galeria=crearBotonAccion("Ver fotografías", "#8c526f");
        galeria.setOnAction(e->abrirGaleria());
        btnHistorial.setOnAction(e -> {
            try {
                java.util.List<HistorialMovimiento> movimientos=api.listarHistorialPorArticulo(articulo.getIdArticulo());
                VistaUtil.abrirMovimientos(owner,movimientos,"Historial · "+VistaUtil.texto(articulo.getNombre()));
            } catch (Exception ex) { VistaUtil.error("No se pudo cargar el historial",ex); }
        });

        btnEditar.setOnAction(e -> FormularioArticulo.mostrar(owner, articulo, articuloEditado -> {
            try {
                api.actualizarArticulo(articuloEditado.getIdArticulo(), articuloEditado);
                mostrarAlerta("Artículo actualizado");
                alVolver.volver();
            } catch (Exception ex) {
                throw new RuntimeException(VistaUtil.mensajeError(ex),ex);
            }
        }));

        btnEliminar.setOnAction(e -> {
            Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION);
            confirmacion.setHeaderText("¿Eliminar este artículo?");
            confirmacion.setContentText(articulo.getNombre());
            confirmacion.showAndWait().ifPresent(respuesta -> {
                if (respuesta == ButtonType.OK) {
                    try {
                        api.borrarArticulo(articulo.getIdArticulo());
                        mostrarAlerta("Artículo eliminado");
                        alVolver.volver();
                    } catch (Exception ex) {
                        mostrarAlerta("Error al eliminar: " + VistaUtil.mensajeError(ex));
                    }
                }
            });
        });

        VBox acciones = new VBox(10);
        acciones.setPadding(new Insets(15));
        acciones.setStyle(
                "-fx-background-color: white;" +
                "-fx-background-radius: 12px;" +
                "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.05), 8, 0, 0, 3);"
        );
        TilePane accionesDisponibles = new TilePane();
        accionesDisponibles.setHgap(9);accionesDisponibles.setVgap(9);accionesDisponibles.setPrefTileWidth(240);
        accionesDisponibles.getChildren().addAll(btnPrestamo,btnEntrega,btnReserva,btnHistorial,btnEditar,btnEliminar,galeria);
        if (java.util.Set.of("ADMINISTRADOR","RESPONSABLE_INVENTARIO").contains(rol)) {
            Button gestionar = crearBotonAccion("Reparación / baja", "#8c526f");
            gestionar.setOnAction(e -> gestionarStock());
            accionesDisponibles.getChildren().add(gestionar);
            boolean sinHistorial = articulo.getStockPorEstado().values().stream().allMatch(n->n==0);
            btnEliminar.setDisable(!sinHistorial);
        }
        acciones.getChildren().addAll(lblAcciones,accionesDisponibles);

        // ===== Scroll =====
        VBox contenido = new VBox(20, tarjeta, lblInfoTitulo, gridInfo, acciones);
        ScrollPane scroll = new ScrollPane(contenido);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: #fdf6fa; -fx-background: #fdf6fa;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        panel.getChildren().addAll(header, scroll);
        return panel;
    }

    private void abrirGaleria(){
        try {
            var fotos=api.fotografiasArticulo(articulo.getIdArticulo()); Dialog<Void> dialogo=new Dialog<>();dialogo.initOwner(owner);dialogo.setTitle("Fotografías · "+articulo.getCodigoInventario());dialogo.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            TilePane mosaico=new TilePane(12,12);mosaico.setPrefColumns(3);
            for(var foto:fotos){try{byte[] bytes=api.leerFotografia(java.util.Objects.toString(foto.get("fotoUrl"),""));Image img=null;if(bytes!=null)img=new Image(new java.io.ByteArrayInputStream(bytes));else if(foto.get("rutaArchivo")!=null){File f=new File(foto.get("rutaArchivo").toString());if(f.isFile())img=new Image(f.toURI().toString());}
                if(img==null||img.isError()){mosaico.getChildren().add(new Label("Imagen no disponible"));continue;}Image imagen=img;ImageView vista=new ImageView(imagen);vista.setFitWidth(200);vista.setFitHeight(160);vista.setPreserveRatio(true);vista.setOnMouseClicked(e->{Dialog<Void> grande=new Dialog<>();grande.initOwner(owner);grande.setTitle("Fotografía");grande.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);ImageView completa=new ImageView(imagen);completa.setPreserveRatio(true);completa.setFitWidth(720);completa.setFitHeight(500);grande.getDialogPane().setContent(completa);grande.showAndWait();});mosaico.getChildren().add(vista);
            }catch(Exception ex){mosaico.getChildren().add(new Label("Imagen no disponible"));}}
            if(fotos.isEmpty())mosaico.getChildren().add(new Label("Este artículo no tiene fotografías."));
            ScrollPane scroll=new ScrollPane(mosaico);scroll.setFitToWidth(true);VBox contenido=new VBox(10,scroll);VBox.setVgrow(scroll,Priority.ALWAYS);
            if(java.util.Set.of("ADMINISTRADOR","RESPONSABLE_INVENTARIO").contains(rol)){
                // El formulario de edición también permite adjuntar fotos conservando las anteriores.
                contenido.getChildren().add(new Label("Para agregar imágenes, utilizá Editar información."));}
            dialogo.getDialogPane().setContent(contenido);dialogo.getDialogPane().setPrefSize(700,450);dialogo.showAndWait();
        }catch(Exception ex){VistaUtil.error("No se pudieron consultar las fotografías",ex);}
    }
    private void gestionarStock() {
        try {
            java.util.Map<String,Integer> stock = articulo.getStockPorEstado();
            java.util.List<String> opciones = new java.util.ArrayList<>();
            if (stock.getOrDefault("DISPONIBLE",0)>0) { opciones.add("DISPONIBLE → REPARACION"); opciones.add("DISPONIBLE → BAJA"); }
            if (stock.getOrDefault("REPARACION",0)>0) { opciones.add("REPARACION → DISPONIBLE"); opciones.add("REPARACION → BAJA"); }
            if (opciones.isEmpty()) { mostrarAlerta("No hay unidades disponibles o en reparación para esta operación."); return; }
            ChoiceDialog<String> opcion = new ChoiceDialog<>(opciones.get(0),opciones);
            opcion.initOwner(owner); opcion.setTitle("Gestionar stock"); opcion.setHeaderText("Seleccioná el cambio de estado");
            var elegido=opcion.showAndWait(); if(elegido.isEmpty()) return;
            String[] estados=elegido.get().split(" → "); int max=stock.getOrDefault(estados[0],0);
            TextInputDialog cantidad=new TextInputDialog("1"); cantidad.initOwner(owner); cantidad.setHeaderText("Cantidad (1 a "+max+")");
            var valor=cantidad.showAndWait(); if(valor.isEmpty()) return;
            int n; try { n=Integer.parseInt(valor.get().trim()); } catch(NumberFormatException ex) { mostrarAlerta("Ingresá una cantidad entera."); return; }
            if(n<1||n>max) { mostrarAlerta("Cantidad fuera del saldo disponible."); return; }
            TextInputDialog motivo=new TextInputDialog(); motivo.initOwner(owner); motivo.setHeaderText("Motivo del cambio de estado");
            var texto=motivo.showAndWait(); if(texto.isEmpty()) return;
            if(texto.get().isBlank()) { mostrarAlerta("El motivo es obligatorio."); return; }
            api.cambiarEstadoStock(articulo.getIdArticulo(),n,estados[0],estados[1],texto.get().trim());
            mostrarAlerta("Stock actualizado. El cambio quedó registrado en el historial."); alVolver.volver();
        } catch(Exception ex) { VistaUtil.error("No se pudo actualizar el stock",ex); }
    }

    private Label crearLabel(String texto) {
        Label lbl = new Label(texto);
        lbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #46505a; -fx-font-weight: bold;");
        return lbl;
    }

    private Label crearValor(String valor) {
        Label lbl = new Label(valor != null && !valor.isEmpty() ? valor : "—");
        lbl.setStyle("-fx-font-size: 13px; -fx-text-fill: #212529;");
        return lbl;
    }

    private Button crearBotonAccion(String texto, String color) {
        Button btn = new Button(texto);
        btn.setPrefWidth(250);
        btn.setPrefHeight(40);
        btn.setStyle(
                "-fx-background-color: " + color + "; -fx-text-fill: white;" +
                "-fx-font-size: 13px; -fx-font-weight: bold;" +
                "-fx-background-radius: 8px; -fx-cursor: hand;" +
                "-fx-alignment: center-left; -fx-padding: 8px 15px;"
        );
        return btn;
    }

    private void mostrarAlerta(String mensaje) {
        Alert alerta = new Alert(Alert.AlertType.INFORMATION);
        alerta.setContentText(mensaje);
        alerta.showAndWait();
    }
}
