package com.ong.desktop.vistas;

import com.ong.desktop.modelos.HistorialMovimiento;
import com.ong.desktop.servicios.ApiServicio;
import com.ong.desktop.servicios.Exportador;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import java.io.File;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Historial auditable con filtros combinados y selección de intervalos inclusivos. */
public class PanelHistorial {
    private final ApiServicio api = new ApiServicio();
    private final Stage owner;
    private final String rol;
    private final TableView<HistorialMovimiento> tabla = new TableView<>();
    private final List<HistorialMovimiento> historial = new ArrayList<>();
    private final CalendarioPeriodo calendario = new CalendarioPeriodo();
    private final TextField buscar = new TextField();
    private final ComboBox<String> tipo = new ComboBox<>();
    private final Label contador = new Label("Cargando movimientos...");
    private final Label estado = new Label();
    private final Button recargar = new Button("Actualizar");

    public PanelHistorial(Stage owner, String rol) {this.owner=owner; this.rol=rol;}
    public VBox construir() {
        VBox panel=new VBox(14); panel.setPadding(new Insets(22));panel.setStyle(VistaUtil.FONDO);
        Label titulo=new Label("Historial y trazabilidad");titulo.setStyle("-fx-font-size:25px;-fx-font-weight:bold;-fx-text-fill:#51233f;");
        Label bajada=new Label("Investigá movimientos por fecha, artículo, responsable y tipo de operación. Doble clic para abrir una ficha.");
        bajada.setWrapText(true);bajada.setStyle("-fx-text-fill:#554650;");
        buscar.setPromptText("Buscar artículo, código, usuario o detalle...");buscar.setPrefWidth(260);
        tipo.getItems().add("Todas las operaciones");tipo.setValue("Todas las operaciones");tipo.setPrefWidth(185);
        buscar.textProperty().addListener((o,a,b)->aplicarFiltros());tipo.valueProperty().addListener((o,a,b)->aplicarFiltros());
        calendario.setAlCambiar(this::aplicarFiltros);
        Button reiniciar=new Button("Quitar filtros"); reiniciar.setOnAction(e->{buscar.clear();tipo.setValue("Todas las operaciones");calendario.asignar(null,null);});
        recargar.setOnAction(e->cargar());
        Button exportar=new Button("Exportar resultado");exportar.setOnAction(e->exportar());
        FlowPane controles=new FlowPane(9,9,buscar,tipo,reiniciar,recargar,exportar);
        controles.setAlignment(Pos.CENTER_LEFT);
        contador.setStyle("-fx-text-fill:#6c5365;-fx-font-weight:bold;");
        estado.setStyle("-fx-text-fill:#82717b;-fx-font-size:12px;");
        construirTabla();
        VBox tablaPanel=new VBox(10,controles,contador,estado,tabla);
        tablaPanel.setPadding(new Insets(14));tablaPanel.setStyle(VistaUtil.TARJETA);
        VBox.setVgrow(tabla,Priority.ALWAYS);
        ScrollPane scrollCalendario=new ScrollPane(calendario);scrollCalendario.setFitToWidth(true);scrollCalendario.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollCalendario.setStyle("-fx-background-color:transparent;-fx-background:transparent;");
        scrollCalendario.setMinWidth(260);scrollCalendario.setPrefWidth(330);
        SplitPane split=new SplitPane(scrollCalendario,tablaPanel);
        split.setDividerPositions(.33);split.setStyle("-fx-background-color:transparent;-fx-box-border:transparent;");
        VBox.setVgrow(split,Priority.ALWAYS);
        panel.getChildren().addAll(titulo,bajada,split);
        if(owner!=null) {
            owner.widthProperty().addListener((o,a,b)->{
                // El calendario apilado evita perder columnas en ventanas angostas.
                Orientation orientacion=b.doubleValue()<1020?Orientation.VERTICAL:Orientation.HORIZONTAL;
                if(split.getOrientation()!=orientacion){split.setOrientation(orientacion);split.setDividerPositions(orientacion==Orientation.VERTICAL?.37:.33);}
            });
            if(owner.getWidth()>0 && owner.getWidth()<1020)split.setOrientation(Orientation.VERTICAL);
        }
        cargar();return panel;
    }
    private void construirTabla(){
        tabla.setPlaceholder(new Label("Todavía no hay operaciones para los filtros elegidos."));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        TableColumn<HistorialMovimiento,String> fecha=new TableColumn<>("Fecha y hora");
        fecha.setCellValueFactory(c->new SimpleStringProperty(VistaUtil.fecha(c.getValue().getFechaRegistro())));fecha.setMinWidth(140);
        TableColumn<HistorialMovimiento,String> articulo=new TableColumn<>("Artículo / código");
        articulo.setCellValueFactory(c->{var a=c.getValue().getArticulo();return new SimpleStringProperty(a==null?"—":VistaUtil.texto(a.getNombre())+" · "+VistaUtil.texto(a.getCodigoInventario()));});articulo.setMinWidth(165);
        TableColumn<HistorialMovimiento,String> operacion=new TableColumn<>("Operación");
        operacion.setCellValueFactory(c->new SimpleStringProperty(VistaUtil.tipo(c.getValue().getTipoOperacion())));operacion.setMinWidth(145);
        TableColumn<HistorialMovimiento,String> unidades=new TableColumn<>("Unid.");
        unidades.setCellValueFactory(c->new SimpleStringProperty(String.valueOf(VistaUtil.cantidad(c.getValue().getCantidad()))));unidades.setMinWidth(48);
        TableColumn<HistorialMovimiento,String> cambio=new TableColumn<>("Cambio de estado");
        cambio.setCellValueFactory(c->new SimpleStringProperty(VistaUtil.texto(c.getValue().getEstadoAnterior())+" → "+VistaUtil.texto(c.getValue().getEstadoNuevo())));cambio.setMinWidth(145);
        TableColumn<HistorialMovimiento,String> responsable=new TableColumn<>("Responsable");
        responsable.setCellValueFactory(c->new SimpleStringProperty(c.getValue().getUsuario()==null?"—":VistaUtil.texto(c.getValue().getUsuario().getNombre())));responsable.setMinWidth(100);
        TableColumn<HistorialMovimiento,String> notas=new TableColumn<>("Observaciones");
        notas.setCellValueFactory(c->new SimpleStringProperty(VistaUtil.texto(c.getValue().getDescripcionMovimiento())));notas.setMinWidth(170);
        TableColumn<HistorialMovimiento,Void> abrir=new TableColumn<>("Ficha");abrir.setMinWidth(72);
        abrir.setCellFactory(col->new TableCell<>() {
            final Button boton = new Button("Abrir");
            {boton.setStyle("-fx-background-color:#f4d9e9;-fx-text-fill:#76264d;-fx-padding:5px 8px;");
             boton.setOnAction(e->{var h=getTableView().getItems().get(getIndex());abrirFicha(h);});}
            @Override protected void updateItem(Void item,boolean vacio){super.updateItem(item,vacio);setGraphic(vacio?null:boton);}
        });
        tabla.getColumns().addAll(fecha,articulo,operacion,unidades,cambio,responsable,notas,abrir);
        tabla.setRowFactory(tv->{TableRow<HistorialMovimiento> row=new TableRow<>();row.setOnMouseClicked(e->{if(e.getClickCount()==2&&!row.isEmpty())abrirFicha(row.getItem());});return row;});
        ContextMenu menu=new ContextMenu(); MenuItem ver=new MenuItem("Ver historial del artículo"); ver.setOnAction(e->{var h=tabla.getSelectionModel().getSelectedItem();if(h!=null && h.getArticulo()!=null){try{VistaUtil.abrirMovimientos(owner,api.listarHistorialPorArticulo(h.getArticulo().getIdArticulo()),"Historial · "+h.getArticulo().getNombre());}catch(Exception x){VistaUtil.error("No se pudo consultar el historial",x);}}});
        MenuItem ficha=new MenuItem("Abrir ficha completa");ficha.setOnAction(e->{var h=tabla.getSelectionModel().getSelectedItem();if(h!=null)abrirFicha(h);});
        menu.getItems().addAll(ficha,ver);tabla.setContextMenu(menu);
    }
    private void abrirFicha(HistorialMovimiento h){if(h!=null&&h.getArticulo()!=null)VistaUtil.abrirArticulo(owner,api,h.getArticulo().getIdArticulo(),rol);}
    private void cargar(){
        recargar.setDisable(true);estado.setText("Consultando movimientos en la API...");
        Task<List<HistorialMovimiento>> tarea=new Task<>(){ @Override protected List<HistorialMovimiento> call() throws Exception{return api.listarHistorial();} };
        tarea.setOnSucceeded(e->{recargar.setDisable(false);historial.clear();historial.addAll(tarea.getValue());
            var fechas=historial.stream().filter(m->m.getFechaRegistro()!=null).map(m->m.getFechaRegistro().toLocalDate()).collect(Collectors.toSet());
            calendario.setDiasConMovimiento(fechas);
            String seleccionado=tipo.getValue();tipo.getItems().setAll("Todas las operaciones");
            historial.stream().map(HistorialMovimiento::getTipoOperacion).filter(Objects::nonNull).distinct().sorted().forEach(tipo.getItems()::add);
            tipo.setValue(tipo.getItems().contains(seleccionado)?seleccionado:"Todas las operaciones");
            estado.setText("Datos actualizados · los filtros son inclusivos en ambas fechas.");aplicarFiltros();});
        tarea.setOnFailed(e->{recargar.setDisable(false);estado.setText("No se pudo cargar la información.");VistaUtil.error("No se pudo cargar el historial",new Exception(tarea.getException()));});
        Thread hilo=new Thread(tarea,"ong-historial");hilo.setDaemon(true);hilo.start();
    }
    private void aplicarFiltros(){
        if(tabla==null)return;
        LocalDate a=calendario.desde(),b=calendario.hasta();
        if(a!=null&&b!=null&&a.isAfter(b)){tabla.setItems(FXCollections.observableArrayList());contador.setText("Revisá el rango de fechas");return;}
        String busqueda=buscar.getText()==null?"":buscar.getText().strip().toLowerCase(Locale.ROOT);
        String t=tipo.getValue();
        List<HistorialMovimiento> resultado=historial.stream().filter(h->{
            if(h.getFechaRegistro()==null||!calendario.incluye(h.getFechaRegistro().toLocalDate()))return false;
            if(t!=null&&!t.equals("Todas las operaciones")&&!t.equals(h.getTipoOperacion()))return false;
            if(busqueda.isEmpty())return true;
            String nombre=h.getArticulo()==null?"":h.getArticulo().toString();
            String usr=h.getUsuario()==null?"":VistaUtil.texto(h.getUsuario().getNombre());
            String texto=(nombre+" "+usr+" "+VistaUtil.texto(h.getDescripcionMovimiento())+" "+VistaUtil.tipo(h.getTipoOperacion())).toLowerCase(Locale.ROOT);
            return texto.contains(busqueda);
        }).sorted(Comparator.comparing(HistorialMovimiento::getFechaRegistro,Comparator.nullsLast(Comparator.reverseOrder()))).collect(Collectors.toList());
        tabla.setItems(FXCollections.observableArrayList(resultado));
        int unidades=resultado.stream().mapToInt(h->VistaUtil.cantidad(h.getCantidad())).sum();
        contador.setText(resultado.size()+" movimientos · "+unidades+" unidades involucradas");
    }
    private void exportar(){
        FileChooser fc=new FileChooser();fc.setTitle("Exportar movimientos filtrados");fc.setInitialFileName("historial_filtrado");
        fc.getExtensionFilters().addAll(new FileChooser.ExtensionFilter("Excel (*.xlsx)","*.xlsx"),new FileChooser.ExtensionFilter("PDF (*.pdf)","*.pdf"));
        File archivo=fc.showSaveDialog(owner);if(archivo==null)return;
        List<String[]> filas=new ArrayList<>();for(HistorialMovimiento h:tabla.getItems())filas.add(new String[]{VistaUtil.fecha(h.getFechaRegistro()),h.getArticulo()==null?"":VistaUtil.texto(h.getArticulo().getCodigoInventario()),h.getArticulo()==null?"":VistaUtil.texto(h.getArticulo().getNombre()),VistaUtil.tipo(h.getTipoOperacion()),String.valueOf(VistaUtil.cantidad(h.getCantidad())),h.getUsuario()==null?"":VistaUtil.texto(h.getUsuario().getNombre()),VistaUtil.texto(h.getDescripcionMovimiento())});
        try{String ruta=archivo.getAbsolutePath();String[] cols={"Fecha","Código","Artículo","Operación","Unidades","Responsable","Observaciones"};
            if(ruta.toLowerCase().endsWith(".pdf"))Exportador.exportarPDF(ruta,"Movimientos filtrados",cols,filas);
            else{if(!ruta.toLowerCase().endsWith(".xlsx"))ruta+=".xlsx";Exportador.exportarExcel(ruta,"Historial",cols,filas);}
            new Alert(Alert.AlertType.INFORMATION,"Exportado: "+ruta).showAndWait();
        }catch(Exception ex){VistaUtil.error("No se pudo exportar",ex);}
    }
}
