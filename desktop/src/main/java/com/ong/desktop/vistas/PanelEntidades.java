package com.ong.desktop.vistas;

import com.ong.desktop.modelos.Entidad;
import com.ong.desktop.servicios.ApiServicio;
import com.ong.desktop.servicios.Exportador;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class PanelEntidades {

    private final ApiServicio api = new ApiServicio();
    private final TableView<Entidad> tabla = new TableView<>();
    private final Stage owner;
    private final String rol;
    private final Label lblContador = new Label();

    private final ObservableList<Entidad> todasLasEntidades = FXCollections.observableArrayList();
    private final TextField txtBuscar = new TextField();
    private final ComboBox<String> cmbTipo = new ComboBox<>();

    public PanelEntidades(Stage owner, String rol) {
        this.owner = owner;
        this.rol = rol;
    }

    public VBox construir() {
        VBox panel = new VBox(15);
        panel.setPadding(new Insets(20));
        panel.setStyle("-fx-background-color: #fdf6fa;");

        HBox breadcrumb = new HBox(10);
        breadcrumb.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        Label lblRuta = new Label("🏠 / Entidades");
        lblRuta.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #d63384;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        lblContador.setStyle("-fx-font-size: 12px; -fx-text-fill: #46505a;");

        breadcrumb.getChildren().addAll(lblRuta, spacer, lblContador);

        txtBuscar.setPromptText("🔍 Buscar por nombre, documento o email...");
        txtBuscar.setPrefWidth(320);
        txtBuscar.setPrefHeight(35);

        cmbTipo.getItems().addAll("Todos", "PERSONA", "FAMILIA", "INSTITUCION", "ORGANIZACION");
        cmbTipo.setValue("Todos");
        cmbTipo.setPrefWidth(180);
        cmbTipo.setPrefHeight(35);

        Button btnLimpiar = new Button("Limpiar");
        btnLimpiar.setStyle("-fx-background-color: #46505a; -fx-text-fill: white; -fx-cursor: hand; -fx-background-radius: 8px;");
        btnLimpiar.setOnAction(e -> {
            txtBuscar.clear();
            cmbTipo.setValue("Todos");
            aplicarFiltros();
        });

        txtBuscar.textProperty().addListener((obs, oldV, newV) -> aplicarFiltros());
        cmbTipo.valueProperty().addListener((obs, oldV, newV) -> aplicarFiltros());

        HBox barraFiltros = new HBox(10, txtBuscar, cmbTipo, btnLimpiar);
        barraFiltros.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        Button btnNuevo = new Button("➕ Nuevo");
        Button btnEditar = new Button("✏ Editar");
        Button btnEliminar = new Button("🗑 Eliminar");
        Button btnRecargar = new Button("🔄 Recargar");
        Button btnExportar = new Button("📊 Exportar");

        btnNuevo.setOnAction(e -> abrirFormulario(null));
        btnEditar.setOnAction(e -> {
            Entidad sel = tabla.getSelectionModel().getSelectedItem();
            if (sel == null) { mostrarAlerta("Seleccioná una entidad primero"); return; }
            abrirFormulario(sel);
        });
        btnEliminar.setOnAction(e -> eliminarSeleccionado());
        btnRecargar.setOnAction(e -> cargar());
        btnExportar.setOnAction(e -> exportar());

        Button historial=new Button("Ver historial"); historial.setOnAction(e->abrirHistorial());
        tabla.setRowFactory(t->{TableRow<Entidad> row=new TableRow<>();row.setOnMouseClicked(e->{if(e.getClickCount()==2&&!row.isEmpty())abrirHistorial();});return row;});
        HBox barraBotones;
        if ("CONSULTA".equals(rol)) {
            barraBotones = new HBox(8, btnRecargar, btnExportar);
        } else if ("USUARIO_OPERATIVO".equals(rol)) {
            barraBotones = new HBox(8, btnNuevo, btnRecargar, btnExportar);
        } else {
            barraBotones = new HBox(8, btnNuevo, btnEditar, btnEliminar, btnRecargar, btnExportar);
        }
        barraBotones.getChildren().add(historial);
        barraBotones.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        TableColumn<Entidad, Integer> colId = new TableColumn<>("ID");
        colId.setCellValueFactory(new PropertyValueFactory<>("idEntidad"));
        colId.setPrefWidth(50);

        TableColumn<Entidad, String> colTipo = new TableColumn<>("Tipo");
        colTipo.setCellValueFactory(new PropertyValueFactory<>("tipo"));
        colTipo.setPrefWidth(120);

        TableColumn<Entidad, String> colNombre = new TableColumn<>("Nombre completo");
        colNombre.setCellValueFactory(new PropertyValueFactory<>("nombreCompleto"));
        colNombre.setPrefWidth(200);

        TableColumn<Entidad, String> colDoc = new TableColumn<>("Documento");
        colDoc.setCellValueFactory(new PropertyValueFactory<>("documentoIdentidad"));
        colDoc.setPrefWidth(120);

        TableColumn<Entidad, String> colTel = new TableColumn<>("Teléfono");
        colTel.setCellValueFactory(new PropertyValueFactory<>("telefono"));
        colTel.setPrefWidth(120);

        TableColumn<Entidad, String> colEmail = new TableColumn<>("Email");
        colEmail.setCellValueFactory(new PropertyValueFactory<>("email"));
        colEmail.setPrefWidth(200);

        tabla.getColumns().addAll(colId, colTipo, colNombre, colDoc, colTel, colEmail);
        VBox.setVgrow(tabla, Priority.ALWAYS);

        panel.getChildren().addAll(breadcrumb, barraFiltros, barraBotones, tabla);

        cargar();
        return panel;
    }

    private static String formatearFecha(Object dato){try{return java.time.LocalDate.parse(dato.toString().substring(0,10)).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));}catch(Exception ex){return "—";}}
    private void abrirHistorial(){
        Entidad t=tabla.getSelectionModel().getSelectedItem(); if(t==null){mostrarAlerta("Seleccioná un tercero.");return;}
        try {
            var datos=api.historialTercero(t.getIdEntidad()); Dialog<Void> dialogo=new Dialog<>();dialogo.initOwner(owner);dialogo.setTitle("Historial · "+t.getNombreCompleto());dialogo.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            TableView<java.util.Map<String,Object>> grilla=new TableView<>();grilla.setPlaceholder(new Label("No hay operaciones para este tercero."));
            String[][] columnas={{"Fecha","fecha"},{"Operación","tipo"},{"Código","codigo"},{"Artículo","descripcion"},{"Unidades","cantidad"},{"Estado","estado"}};
            for(String[] c:columnas){TableColumn<java.util.Map<String,Object>,String> col=new TableColumn<>(c[0]);col.setCellValueFactory(v->new javafx.beans.property.SimpleStringProperty("fecha".equals(c[1])?formatearFecha(v.getValue().get(c[1])):java.util.Objects.toString(v.getValue().get(c[1]),"—")));grilla.getColumns().add(col);}
            grilla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);grilla.getItems().setAll(datos);
            ComboBox<String> filtro=new ComboBox<>();filtro.getItems().addAll("Todas","Donación recibida","Entrega definitiva","Préstamo","Devolución","Reserva");filtro.setValue("Todas");filtro.valueProperty().addListener((o,a,b)->grilla.getItems().setAll(datos.stream().filter(m->"Todas".equals(b)||b.equals(m.get("tipo"))).toList()));
            Button abrir=new Button("Abrir artículo");abrir.setOnAction(e->{var fila=grilla.getSelectionModel().getSelectedItem();if(fila!=null&&fila.get("idArticulo") instanceof Number n)VistaUtil.abrirArticulo(owner,api,n.intValue(),rol);});
            VBox contenido=new VBox(10,new Label(t.getNombreCompleto()+" · CI "+java.util.Objects.toString(t.getDocumentoIdentidad(),"Pendiente")),new HBox(8,filtro,abrir),grilla);VBox.setVgrow(grilla,Priority.ALWAYS);dialogo.getDialogPane().setContent(contenido);dialogo.getDialogPane().setPrefSize(850,520);dialogo.showAndWait();
        }catch(Exception ex){VistaUtil.error("No se pudo cargar el historial del tercero",ex);}
    }
    private void cargar() {
        try {
            List<Entidad> lista = api.listarEntidades();
            todasLasEntidades.setAll(lista);
            aplicarFiltros();
        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("No se pudo conectar con la API:\n" + e.getMessage());
        }
    }

    private void aplicarFiltros() {
        String texto = txtBuscar.getText() != null ? txtBuscar.getText().toLowerCase().trim() : "";
        String tipo = cmbTipo.getValue();

        List<Entidad> filtrados = todasLasEntidades.stream()
                .filter(en -> {
                    if (!texto.isEmpty()) {
                        String nom = en.getNombreCompleto() != null ? en.getNombreCompleto().toLowerCase() : "";
                        String doc = en.getDocumentoIdentidad() != null ? en.getDocumentoIdentidad().toLowerCase() : "";
                        String mail = en.getEmail() != null ? en.getEmail().toLowerCase() : "";
                        if (!SelectorTercero.coincide(en,texto)) return false;
                    }
                    if (tipo != null && !tipo.equals("Todos")) {
                        if (!tipo.equals(en.getTipo())) return false;
                    }
                    return true;
                })
                .collect(Collectors.toList());

        tabla.setItems(FXCollections.observableArrayList(filtrados));
        lblContador.setText("Mostrando " + filtrados.size() + " entidades");
    }

    private void abrirFormulario(Entidad existente) {
        FormularioEntidad.mostrar(owner, existente, entidad -> {
            try {
                if (entidad.getIdEntidad() == null) {
                    api.crearEntidad(entidad);
                } else {
                    api.actualizarEntidad(entidad.getIdEntidad(), entidad);
                }
                cargar();
            } catch (Exception ex) {
                ex.printStackTrace();
                throw new IllegalStateException(VistaUtil.mensajeError(ex), ex);
            }
        });
    }

    private void eliminarSeleccionado() {
        Entidad sel = tabla.getSelectionModel().getSelectedItem();
        if (sel == null) { mostrarAlerta("Seleccioná una entidad primero"); return; }
        Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION);
        confirmacion.setHeaderText("¿Eliminar esta entidad?");
        confirmacion.setContentText(sel.getNombreCompleto());
        confirmacion.showAndWait().ifPresent(respuesta -> {
            if (respuesta == ButtonType.OK) {
                try {
                    api.borrarEntidad(sel.getIdEntidad());
                    cargar();
                } catch (Exception ex) {
                    mostrarAlerta("Error al eliminar:\n" + VistaUtil.mensajeError(ex));
                }
            }
        });
    }

    private void exportar() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Guardar reporte de entidades");
        fc.setInitialFileName("entidades");
        fc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Excel (*.xlsx)", "*.xlsx"),
                new FileChooser.ExtensionFilter("PDF (*.pdf)", "*.pdf")
        );
        File archivo = fc.showSaveDialog(owner);
        if (archivo == null) return;
        try {
            String[] encabezados = {"ID", "Tipo", "Nombre", "Documento", "Teléfono", "Email", "Dirección"};
            List<String[]> filas = new ArrayList<>();
            for (Entidad en : tabla.getItems()) {
                filas.add(new String[]{
                        String.valueOf(en.getIdEntidad()),
                        en.getTipo() != null ? en.getTipo() : "",
                        en.getNombreCompleto() != null ? en.getNombreCompleto() : "",
                        en.getDocumentoIdentidad() != null ? en.getDocumentoIdentidad() : "",
                        en.getTelefono() != null ? en.getTelefono() : "",
                        en.getEmail() != null ? en.getEmail() : "",
                        en.getDireccion() != null ? en.getDireccion() : ""
                });
            }
            String ruta = archivo.getAbsolutePath();
            if (ruta.toLowerCase().endsWith(".pdf")) {
                Exportador.exportarPDF(ruta, "Reporte de Entidades", encabezados, filas);
            } else {
                if (!ruta.toLowerCase().endsWith(".xlsx")) ruta += ".xlsx";
                Exportador.exportarExcel(ruta, "Entidades", encabezados, filas);
            }
            mostrarAlerta("Reporte exportado:\n" + ruta);
        } catch (Exception ex) {
            mostrarAlerta("Error al exportar:\n" + VistaUtil.mensajeError(ex));
        }
    }

    private void mostrarAlerta(String mensaje) {
        Alert alerta = new Alert(Alert.AlertType.INFORMATION);
        alerta.setContentText(mensaje);
        alerta.showAndWait();
    }
}
