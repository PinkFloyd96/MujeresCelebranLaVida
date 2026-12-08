package com.ong.desktop.vistas;

import com.ong.desktop.modelos.*;
import com.ong.desktop.servicios.ApiServicio;
import com.ong.desktop.servicios.Exportador;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Analítica visual: los datos vienen de la API, nunca de cantidades simuladas. */
public class PanelReportes {
    private final ApiServicio api=new ApiServicio();
    private final Stage owner;
    private final String rol;
    private final DatePicker inicio=new DatePicker(LocalDate.now().minusDays(29));
    private final DatePicker fin=new DatePicker(LocalDate.now());
    private final Label estado=new Label("Cargando datos...");
    private final FlowPane indicadores=new FlowPane(11,11);
    private final TilePane graficos=new TilePane();
    private final TableView<HistorialMovimiento> tablaMovimientos=new TableView<>();
    private final TableView<Prestamo> tablaPrestamos=new TableView<>();
    private final TableView<Articulo> tablaInventario=new TableView<>();
    private final TextField filtroArticulo=new TextField();
    private final Button recargar=new Button("Actualizar datos");
    private Datos datos=new Datos();
    private VBox contenido;
    private final DateTimeFormatter ddmm=DateTimeFormatter.ofPattern("dd/MM");
    public PanelReportes(Stage owner){this(owner,"CONSULTA");}
    public PanelReportes(Stage owner,String rol){this.owner=owner;this.rol=rol;}

    public VBox construir(){
        VBox raiz=new VBox(16);raiz.setPadding(new Insets(24));raiz.setStyle(VistaUtil.FONDO);
        Label titulo=new Label("Centro de informes");titulo.setStyle("-fx-font-size:26px;-fx-font-weight:bold;-fx-text-fill:#51233f;");
        Label descripcion=new Label("Estadísticas del inventario, entradas, salidas y préstamos. Seleccioná fechas para analizar un período.");
        descripcion.setStyle("-fx-text-fill:#554650;");descripcion.setWrapText(true);
        Label lblInicio=new Label("Desde");Label lblFin=new Label("Hasta");
        Button ultimos30=botonSecundario("30 días",()->{inicio.setValue(LocalDate.now().minusDays(29));fin.setValue(LocalDate.now());});
        Button ultimos90=botonSecundario("90 días",()->{inicio.setValue(LocalDate.now().minusDays(89));fin.setValue(LocalDate.now());});
        Button todos=botonSecundario("Todo el historial",()->{inicio.setValue(null);fin.setValue(null);});
        recargar.setOnAction(e->cargar());
        FlowPane filtros=new FlowPane(10,10,lblInicio,inicio,lblFin,fin,ultimos30,ultimos90,todos,recargar);
        filtros.setAlignment(Pos.CENTER_LEFT);filtros.setPadding(new Insets(14));filtros.setStyle(VistaUtil.TARJETA);
        estado.setWrapText(true);estado.setStyle("-fx-text-fill:#695768;");
        inicio.valueProperty().addListener((o,a,b)->actualizar());fin.valueProperty().addListener((o,a,b)->actualizar());
        contenido=new VBox(18);contenido.setFillWidth(true);
        ScrollPane scroll=new ScrollPane(contenido);scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background:transparent;-fx-background-color:transparent;");
        VBox.setVgrow(scroll,Priority.ALWAYS);
        raiz.getChildren().addAll(titulo,descripcion,filtros,estado,scroll);
        construirTablas();
        cargar();return raiz;
    }
    private Button botonSecundario(String texto,Runnable accion){
        Button b=new Button(texto);b.setStyle("-fx-background-color:#f7e9f2;-fx-text-fill:#852c5f;-fx-padding:8px 12px;");b.setOnAction(e->accion.run());return b;
    }
    private static class Datos{
        List<Articulo> articulos=List.of();List<Categoria> categorias=List.of();List<Ubicacion> ubicaciones=List.of();
        List<HistorialMovimiento> movimientos=List.of();List<Prestamo> prestamos=List.of();
        List<DonacionRecepcion> donaciones=List.of();List<EntregaDefinitiva> entregas=List.of();
        List<Map<String,Object>> stock=List.of();
    }
    private void cargar(){
        recargar.setDisable(true);estado.setText("Consultando información actualizada de PostgreSQL mediante la API...");
        Task<Datos> tarea=new Task<>(){ @Override protected Datos call() throws Exception {
            Datos d=new Datos();d.articulos=api.listarArticulos();d.categorias=api.listarCategorias();d.ubicaciones=api.listarUbicaciones();
            d.movimientos=api.listarHistorial();d.prestamos=api.listarPrestamos();d.donaciones=api.listarDonaciones();d.entregas=api.listarEntregas();d.stock=api.listarStock();return d;
        }};
        tarea.setOnSucceeded(e->{recargar.setDisable(false);datos=tarea.getValue();actualizar();});
        tarea.setOnFailed(e->{recargar.setDisable(false);estado.setText("No se pudieron obtener los reportes. Verificá la API.");VistaUtil.error("Fallo al cargar los informes",new Exception(tarea.getException()));});
        Thread hilo=new Thread(tarea,"ong-informes");hilo.setDaemon(true);hilo.start();
    }
    private boolean enPeriodo(LocalDate fecha){if(fecha==null)return false;return (inicio.getValue()==null||!fecha.isBefore(inicio.getValue()))&&(fin.getValue()==null||!fecha.isAfter(fin.getValue()));}
    private List<HistorialMovimiento> movimientosPeriodo(){return datos.movimientos.stream().filter(m->m.getFechaRegistro()!=null&&enPeriodo(m.getFechaRegistro().toLocalDate())).sorted(Comparator.comparing(HistorialMovimiento::getFechaRegistro).reversed()).toList();}
    private boolean pendiente(Prestamo p){
        if("ANULADO".equals(p.getEstado()) || "DEVUELTO".equals(p.getEstado())) return false;
        if(p.getCantidadPendiente()!=null)return p.getCantidadPendiente()>0;
        if(p.getEstado()!=null)return !Set.of("DEVUELTO","CERRADO","CANCELADO","COMPLETADO").contains(p.getEstado().toUpperCase(Locale.ROOT));
        return p.getFechaRealDevolucion()==null;
    }
    private void actualizar(){
        if(contenido==null)return;
        if(inicio.getValue()!=null&&fin.getValue()!=null&&inicio.getValue().isAfter(fin.getValue())){
            estado.setText("La fecha inicial no puede ser posterior a la final.");contenido.getChildren().clear();return;
        }
        List<HistorialMovimiento> movimientos=movimientosPeriodo();
        List<Prestamo> vigentes=datos.prestamos.stream().filter(this::pendiente).toList();
        List<Prestamo> vencidos=vigentes.stream().filter(p->p.getFechaPrevistaDevolucion()!=null&&p.getFechaPrevistaDevolucion().isBefore(LocalDate.now())).toList();
        int disponibles=stockEstado("DISPONIBLE");
        int stock=datos.stock.stream().filter(m->!Set.of("ENTREGADO","BAJA").contains(Objects.toString(m.get("estado"),"").toUpperCase(Locale.ROOT))).mapToInt(m->stockCantidad(m)).sum();
        int minimo= (int)datos.articulos.stream().filter(a->a.getStockMinimo()!=null&&a.getStockMinimo()>0&&VistaUtil.cantidad(a.getCantidadDisponible())<=a.getStockMinimo()).count();
        long donaciones=datos.donaciones.stream().filter(d->d.getFechaRecepcion()!=null&&enPeriodo(d.getFechaRecepcion().toLocalDate())).count();
        long entregas=datos.entregas.stream().filter(d->d.getFechaEntrega()!=null&&enPeriodo(d.getFechaEntrega().toLocalDate())).count();
        indicadores.getChildren().setAll(
            VistaUtil.tarjeta("Artículos registrados",""+datos.articulos.size(),"Referencias en el inventario"),
            VistaUtil.tarjeta("Unidades disponibles",""+disponibles,"De "+stock+" unidades activas"),
            VistaUtil.tarjeta("Donaciones del período",""+donaciones,"Recepciones registradas"),
            VistaUtil.tarjeta("Entregas del período",""+entregas,"Operaciones definitivas"),
            VistaUtil.tarjeta("Préstamos pendientes",""+vigentes.size(),""+vencidos.size()+" vencidos actualmente"),
            VistaUtil.tarjeta("Reservadas",""+stockEstado("RESERVADO"),"Unidades apartadas"),
            VistaUtil.tarjeta("Prestadas",""+stockEstado("PRESTADO"),"Unidades fuera de sede"),
            VistaUtil.tarjeta("En reparación",""+stockEstado("REPARACION"),"No disponibles para entregar"),
            VistaUtil.tarjeta("Alertas de mínimo",""+minimo,"Artículos bajo el umbral configurado")
        );
        graficos.getChildren().clear();
        graficos.getChildren().addAll(
            tarjetaGrafico("Distribución de stock",graficoStock(stock,disponibles)),
            tarjetaGrafico("Unidades disponibles por categoría",graficoCategoria()),
            tarjetaGrafico("Unidades disponibles por ubicación",graficoUbicacion()),
            tarjetaGrafico("Movimientos por operación · período",graficoOperaciones(movimientos)),
            tarjetaGrafico("Evolución de movimientos · período",graficoTendencia(movimientos)),
            tarjetaGrafico("Situación de préstamos",graficoPrestamos(vigentes,vencidos))
        );
        tablaMovimientos.setItems(FXCollections.observableArrayList(movimientos));
        tablaPrestamos.setItems(FXCollections.observableArrayList(vigentes));
        filtrarInventario();
        Label movTitulo=subtitulo("Detalle de movimientos del período");
        Button exportMov=new Button("Exportar movimientos");exportMov.setOnAction(e->exportarMovimientos());
        Button exportStock=new Button("Exportar inventario");exportStock.setOnAction(e->exportarInventario());
        MenuButton otros=new MenuButton("Más exportaciones");
        MenuItem categorias=new MenuItem("Stock por categoría");categorias.setOnAction(e->exportarAgrupado("categorias",nombresCategoria()));
        MenuItem ubicaciones=new MenuItem("Stock por ubicación");ubicaciones.setOnAction(e->exportarAgrupado("ubicaciones",nombresUbicacion()));
        MenuItem prestamo=new MenuItem("Préstamos pendientes");prestamo.setOnAction(e->exportarPrestamos(false));
        MenuItem vencidosExport=new MenuItem("Préstamos vencidos");vencidosExport.setOnAction(e->exportarPrestamos(true));
        MenuItem recepciones=new MenuItem("Donaciones del período");recepciones.setOnAction(e->exportarDonaciones());
        MenuItem entregasExport=new MenuItem("Entregas del período");entregasExport.setOnAction(e->exportarEntregas());
        MenuItem devoluciones=new MenuItem("Devoluciones del período");devoluciones.setOnAction(e->exportarDevoluciones());
        MenuItem historialArticulo=new MenuItem("Historial de un artículo");historialArticulo.setOnAction(e->exportarHistorialArticulo());
        MenuItem stockDisponible=new MenuItem("Solo stock disponible");stockDisponible.setOnAction(e->exportarDisponible());
        otros.getItems().addAll(categorias,ubicaciones,prestamo,vencidosExport,recepciones,entregasExport,devoluciones,historialArticulo,stockDisponible);
        FlowPane exportacion=new FlowPane(10,10,exportMov,exportStock,otros);
        TitledPane movimientosPanel=plegable("Movimientos · "+movimientos.size(),tablaMovimientos,true);
        TitledPane prestamosPanel=plegable("Préstamos pendientes · "+vigentes.size(),tablaPrestamos,false);
        VBox inventario=new VBox(9);filtroArticulo.setPromptText("Buscar por artículo o código...");
        filtroArticulo.setMaxWidth(380);
        if(filtroArticulo.getProperties().putIfAbsent("listenerInstalado",Boolean.TRUE)==null)
            filtroArticulo.textProperty().addListener((o,a,b)->filtrarInventario());
        inventario.getChildren().addAll(filtroArticulo,tablaInventario);
        TitledPane inventarioPanel=plegable("Inventario consultable · "+datos.articulos.size(),inventario,false);
        graficos.setPrefTileWidth(420);graficos.setPrefTileHeight(360);
        graficos.setHgap(14);graficos.setVgap(14);
        graficos.setAlignment(Pos.TOP_LEFT);
        contenido.getChildren().setAll(subtitulo("Panorama de la organización"),indicadores,
            subtitulo("Indicadores visuales"),graficos,movTitulo,exportacion,movimientosPanel,prestamosPanel,inventarioPanel);
        estado.setText("Actualizado · Período: "+(inicio.getValue()==null?"sin límite":inicio.getValue())+" a "+(fin.getValue()==null?"sin límite":fin.getValue())+" · "+movimientos.size()+" movimientos");
    }
    private Label subtitulo(String titulo){Label l=new Label(titulo);l.setStyle("-fx-font-size:18px;-fx-font-weight:bold;-fx-text-fill:#51233f;");return l;}
    private TitledPane plegable(String nombre,javafx.scene.Node contenido,boolean expandido){TitledPane p=new TitledPane(nombre,contenido);p.setExpanded(expandido);p.setCollapsible(true);p.setStyle("-fx-font-size:13px;");return p;}
    private VBox tarjetaGrafico(String nombre,Chart chart){
        Label titulo=new Label(nombre);titulo.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:#51233f;");titulo.setWrapText(true);
        chart.setAnimated(false);chart.setPrefHeight(305);chart.setMinHeight(270);
        VBox contenedor=new VBox(8,titulo,chart);contenedor.setPadding(new Insets(15));
        contenedor.setPrefWidth(420);contenedor.setMinHeight(350);
        contenedor.setStyle(VistaUtil.TARJETA);VBox.setVgrow(chart,Priority.ALWAYS);return contenedor;
    }
    private static String estadoNombre(String estado){return switch(estado){case "DISPONIBLE"->"Disponible";case "RESERVADO"->"Reservado";case "PRESTADO"->"Prestado";case "REPARACION"->"En reparación";default->estado;};}
    private static int stockCantidad(Map<String,Object> fila) {Object v=fila.get("cantidad");return v instanceof Number n?Math.max(0,n.intValue()):0;}
    private int stockEstado(String estado) {return datos.stock.stream().filter(f->estado.equalsIgnoreCase(Objects.toString(f.get("estado"),""))).mapToInt(PanelReportes::stockCantidad).sum();}
    private Chart graficoStock(int stock,int disponibles){
        PieChart grafico=new PieChart();grafico.setLegendVisible(true);
        for(String estado:List.of("DISPONIBLE","RESERVADO","PRESTADO","REPARACION")) {
            int unidades=stockEstado(estado);if(unidades>0)grafico.getData().add(new PieChart.Data(estadoNombre(estado)+": "+unidades,unidades));
        }
        int otros=Math.max(0,stock-stockEstado("DISPONIBLE")-stockEstado("RESERVADO")-stockEstado("PRESTADO")-stockEstado("REPARACION"));
        if(otros>0)grafico.getData().add(new PieChart.Data("Otros: "+otros,otros));
        return grafico;
    }
    private Map<Integer,String> nombresCategoria(){return datos.categorias.stream().filter(c->c.getIdCategoria()!=null).collect(Collectors.toMap(Categoria::getIdCategoria,c->VistaUtil.texto(c.getNombre()),(a,b)->a));}
    private Map<Integer,String> nombresUbicacion(){return datos.ubicaciones.stream().filter(u->u.getIdUbicacion()!=null).collect(Collectors.toMap(Ubicacion::getIdUbicacion,u->VistaUtil.texto(u.getNombre()),(a,b)->a));}
    private Chart graficoCategoria(){Map<Integer,String> nombres=nombresCategoria();return barras(datos.articulos.stream().collect(Collectors.groupingBy(a->nombres.getOrDefault(a.getIdCategoria(),"Sin categoría"),Collectors.summingInt(a->VistaUtil.cantidad(a.getCantidadDisponible())))),"Unidades");}
    private Chart graficoUbicacion(){Map<Integer,String> nombres=nombresUbicacion();return barras(datos.articulos.stream().collect(Collectors.groupingBy(a->nombres.getOrDefault(a.getIdUbicacion(),"Sin ubicación"),Collectors.summingInt(a->VistaUtil.cantidad(a.getCantidadDisponible())))),"Unidades");}
    private Chart graficoOperaciones(List<HistorialMovimiento> movimientos){Map<String,Integer> porTipo=movimientos.stream().collect(Collectors.groupingBy(m->VistaUtil.tipo(m.getTipoOperacion()),Collectors.summingInt(m->1)));return barras(porTipo,"Movimientos");}
    private Chart graficoPrestamos(List<Prestamo> vigentes,List<Prestamo> vencidos){
        PieChart grafico=new PieChart();grafico.setLegendVisible(true);
        grafico.getData().add(new PieChart.Data("Al día: "+Math.max(0,vigentes.size()-vencidos.size()),Math.max(0,vigentes.size()-vencidos.size())));
        grafico.getData().add(new PieChart.Data("Vencidos: "+vencidos.size(),vencidos.size()));return grafico;
    }
    private Chart graficoTendencia(List<HistorialMovimiento> movimientos){
        Map<LocalDate,Long> porFecha=movimientos.stream().filter(m->m.getFechaRegistro()!=null)
            .collect(Collectors.groupingBy(m->m.getFechaRegistro().toLocalDate(),TreeMap::new,Collectors.counting()));
        LineChart<String,Number> grafico=new LineChart<>(new CategoryAxis(),new NumberAxis());
        grafico.setLegendVisible(false);
        XYChart.Series<String,Number> serie=new XYChart.Series<>();
        LocalDate a=inicio.getValue(),b=fin.getValue();
        if(a==null)a=porFecha.isEmpty()?LocalDate.now().minusDays(29):Collections.min(porFecha.keySet());
        if(b==null)b=porFecha.isEmpty()?LocalDate.now():Collections.max(porFecha.keySet());
        long dias=java.time.temporal.ChronoUnit.DAYS.between(a,b)+1;
        if(dias>0 && dias<=60){
            for(LocalDate dia=a;!dia.isAfter(b);dia=dia.plusDays(1))
                serie.getData().add(new XYChart.Data<>(dia.format(ddmm),porFecha.getOrDefault(dia,0L)));
        }else if(dias>0){
            // Rangos grandes: agrupar por semanas para evitar centenares de etiquetas.
            Map<LocalDate,Long> porSemana=new TreeMap<>();
            for(var entry:porFecha.entrySet()){
                LocalDate comienzo=entry.getKey().with(java.time.DayOfWeek.MONDAY);
                porSemana.merge(comienzo,entry.getValue(),Long::sum);
            }
            for(var entry:porSemana.entrySet())serie.getData().add(new XYChart.Data<>(entry.getKey().format(ddmm),entry.getValue()));
        }
        grafico.getData().add(serie);grafico.setCreateSymbols(false);return grafico;
    }
    private Chart barras(Map<String,Integer> datos,String etiqueta){
        // Barras horizontales: los nombres de categoría y ubicación son legibles.
        BarChart<Number,String> grafico=new BarChart<>(new NumberAxis(),new CategoryAxis());
        grafico.setLegendVisible(false);
        XYChart.Series<Number,String> serie=new XYChart.Series<>();serie.setName(etiqueta);
        datos.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).limit(9)
            .forEach(e->serie.getData().add(new XYChart.Data<>(e.getValue(),e.getKey())));
        grafico.getData().add(serie);grafico.setBarGap(3);grafico.setCategoryGap(8);return grafico;
    }
    private void construirTablas(){
        tablaMovimientos.setPlaceholder(new Label("Sin movimientos en el período elegido"));
        columna(tablaMovimientos,"Fecha",m->VistaUtil.fecha(m.getFechaRegistro()),153);
        columna(tablaMovimientos,"Artículo",m->m.getArticulo()==null?"—":VistaUtil.texto(m.getArticulo().getNombre()),190);
        columna(tablaMovimientos,"Operación",m->VistaUtil.tipo(m.getTipoOperacion()),155);
        columna(tablaMovimientos,"Cantidad",m->""+VistaUtil.cantidad(m.getCantidad()),80);
        columna(tablaMovimientos,"Responsable",m->m.getUsuario()==null?"—":VistaUtil.texto(m.getUsuario().getNombre()),150);
        columna(tablaMovimientos,"Observaciones",m->VistaUtil.texto(m.getDescripcionMovimiento()),260);
        tablaMovimientos.setPrefHeight(320);
        tablaMovimientos.setRowFactory(tv->{TableRow<HistorialMovimiento> row=new TableRow<>();row.setOnMouseClicked(e->{if(e.getClickCount()==2&&!row.isEmpty()&&row.getItem().getArticulo()!=null)VistaUtil.abrirArticulo(owner,api,row.getItem().getArticulo().getIdArticulo(),rol);});return row;});
        tablaPrestamos.setPlaceholder(new Label("No hay préstamos pendientes"));
        columna(tablaPrestamos,"Préstamo",p->"#"+p.getIdPrestamo(),75);
        columna(tablaPrestamos,"Artículo",p->p.getArticulo()==null?"—":VistaUtil.texto(p.getArticulo().getNombre()),190);
        columna(tablaPrestamos,"Receptor",p->p.getReceptor()==null?"—":VistaUtil.texto(p.getReceptor().getNombreCompleto()),165);
        columna(tablaPrestamos,"Pendiente",p->""+(p.getCantidadPendiente()==null?VistaUtil.cantidad(p.getCantidad()):p.getCantidadPendiente()),80);
        columna(tablaPrestamos,"Devolución prevista",p->p.getFechaPrevistaDevolucion()==null?"—":p.getFechaPrevistaDevolucion().toString(),145);
        columna(tablaPrestamos,"Situación",p->p.getFechaPrevistaDevolucion()!=null&&p.getFechaPrevistaDevolucion().isBefore(LocalDate.now())?"VENCIDO":"En plazo",110);
        tablaPrestamos.setPrefHeight(300);
        tablaPrestamos.setRowFactory(tv->{TableRow<Prestamo> row=new TableRow<>();row.setOnMouseClicked(e->{if(e.getClickCount()==2&&!row.isEmpty()&&row.getItem().getArticulo()!=null)VistaUtil.abrirArticulo(owner,api,row.getItem().getArticulo().getIdArticulo(),rol);});return row;});
        columna(tablaInventario,"Código",a->VistaUtil.texto(a.getCodigoInventario()),125);
        columna(tablaInventario,"Artículo",a->VistaUtil.texto(a.getNombre()),220);
        columna(tablaInventario,"Stock activo",a->""+VistaUtil.cantidad(a.getCantidad()),110);
        columna(tablaInventario,"Disponible",a->""+VistaUtil.cantidad(a.getCantidadDisponible()),105);
        columna(tablaInventario,"Estado",a->VistaUtil.texto(a.getEstadoActual()),135);
        tablaInventario.setPrefHeight(300);
        tablaInventario.setRowFactory(tv->{TableRow<Articulo> row=new TableRow<>();row.setOnMouseClicked(e->{if(e.getClickCount()==2&&!row.isEmpty())VistaUtil.abrirArticulo(owner,api,row.getItem().getIdArticulo(),rol);});return row;});
        tablaMovimientos.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tablaPrestamos.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tablaInventario.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
    }
    private <T> void columna(TableView<T> tabla,String nombre,Function<T,String> datos,int ancho){
        TableColumn<T,String> columna=new TableColumn<>(nombre);columna.setCellValueFactory(c->new SimpleStringProperty(datos.apply(c.getValue())));columna.setPrefWidth(ancho);columna.setMinWidth(Math.min(75,ancho));tabla.getColumns().add(columna);
    }
    private void filtrarInventario(){
        String filtro=filtroArticulo.getText()==null?"":filtroArticulo.getText().strip().toLowerCase(Locale.ROOT);
        tablaInventario.setItems(FXCollections.observableArrayList(datos.articulos.stream().filter(a->(VistaUtil.texto(a.getNombre())+" "+VistaUtil.texto(a.getCodigoInventario())).toLowerCase(Locale.ROOT).contains(filtro)).toList()));
    }
    private void exportarMovimientos(){
        List<String[]> filas=new ArrayList<>();for(var m:tablaMovimientos.getItems())filas.add(new String[]{VistaUtil.fecha(m.getFechaRegistro()),m.getArticulo()==null?"":VistaUtil.texto(m.getArticulo().getCodigoInventario()),m.getArticulo()==null?"":VistaUtil.texto(m.getArticulo().getNombre()),VistaUtil.tipo(m.getTipoOperacion()),""+VistaUtil.cantidad(m.getCantidad()),m.getUsuario()==null?"":VistaUtil.texto(m.getUsuario().getNombre())});
        exportar("movimientos_por_periodo","Movimientos del período",new String[]{"Fecha","Código","Artículo","Movimiento","Unidades","Responsable"},filas);
    }
    private void exportarInventario(){
        List<String[]> filas=new ArrayList<>();for(var a:tablaInventario.getItems())filas.add(new String[]{VistaUtil.texto(a.getCodigoInventario()),VistaUtil.texto(a.getNombre()),""+VistaUtil.cantidad(a.getCantidad()),""+VistaUtil.cantidad(a.getCantidadDisponible()),VistaUtil.texto(a.getEstadoActual())});
        exportar("inventario_actual","Inventario actual",new String[]{"Código","Artículo","Stock activo","Disponible","Estado"},filas);
    }
    private void exportarAgrupado(String tipo,Map<Integer,String> nombres){
        Map<String,Integer> agrupado=datos.articulos.stream().collect(Collectors.groupingBy(
            a->nombres.getOrDefault("categorias".equals(tipo)?a.getIdCategoria():a.getIdUbicacion(),"Sin asignar"),
            Collectors.summingInt(a->VistaUtil.cantidad(a.getCantidadDisponible()))));
        List<String[]> filas=new ArrayList<>();agrupado.forEach((nombre,unidades)->filas.add(new String[]{nombre,""+unidades}));
        exportar("stock_por_"+tipo,"Stock por "+tipo,new String[]{tipo,"Unidades disponibles"},filas);
    }
    private void exportarPrestamos(boolean vencidos){
        List<String[]> filas=new ArrayList<>();for(Prestamo p:datos.prestamos){if(!pendiente(p))continue;
            boolean vencido=p.getFechaPrevistaDevolucion()!=null&&p.getFechaPrevistaDevolucion().isBefore(LocalDate.now());if(vencidos&&!vencido)continue;
            filas.add(new String[]{""+p.getIdPrestamo(),p.getArticulo()==null?"":VistaUtil.texto(p.getArticulo().getNombre()),p.getReceptor()==null?"":VistaUtil.texto(p.getReceptor().getNombreCompleto()),""+(p.getCantidadPendiente()==null?VistaUtil.cantidad(p.getCantidad()):p.getCantidadPendiente()),p.getFechaPrevistaDevolucion()==null?"":p.getFechaPrevistaDevolucion().toString(),vencido?"Vencido":"En plazo"});
        }exportar(vencidos?"prestamos_vencidos":"prestamos_vigentes",vencidos?"Préstamos vencidos":"Préstamos pendientes",new String[]{"Nº","Artículo","Receptor","Unidades","Fecha prevista","Situación"},filas);
    }
    private void exportarDonaciones(){List<String[]> filas=new ArrayList<>();for(DonacionRecepcion d:datos.donaciones){if(d.getFechaRecepcion()==null||!enPeriodo(d.getFechaRecepcion().toLocalDate()))continue;
        filas.add(new String[]{""+d.getIdDonacion(),VistaUtil.fecha(d.getFechaRecepcion()),d.getDonante()==null?"":VistaUtil.texto(d.getDonante().getNombreCompleto()),VistaUtil.texto(d.getObservaciones())});}
        exportar("donaciones_del_periodo","Donaciones recibidas",new String[]{"ID","Fecha","Donante","Observaciones"},filas);
    }
    private void exportarEntregas(){List<String[]> filas=new ArrayList<>();for(EntregaDefinitiva e:datos.entregas){if(e.getFechaEntrega()==null||!enPeriodo(e.getFechaEntrega().toLocalDate()))continue;
        filas.add(new String[]{""+e.getIdEntrega(),VistaUtil.fecha(e.getFechaEntrega()),e.getArticulo()==null?"":VistaUtil.texto(e.getArticulo().getNombre()),e.getReceptor()==null?"":VistaUtil.texto(e.getReceptor().getNombreCompleto()),""+VistaUtil.cantidad(e.getCantidad())});}
        exportar("entregas_del_periodo","Entregas del período",new String[]{"ID","Fecha","Artículo","Receptor","Unidades"},filas);
    }
    private void exportarDevoluciones(){
        List<String[]> filas=new ArrayList<>();for(HistorialMovimiento m:movimientosPeriodo()){
            if(!"DEVOLUCION".equalsIgnoreCase(m.getTipoOperacion()))continue;
            filas.add(new String[]{VistaUtil.fecha(m.getFechaRegistro()),m.getArticulo()==null?"":VistaUtil.texto(m.getArticulo().getCodigoInventario()),m.getArticulo()==null?"":VistaUtil.texto(m.getArticulo().getNombre()),""+VistaUtil.cantidad(m.getCantidad()),m.getUsuario()==null?"":VistaUtil.texto(m.getUsuario().getNombre())});
        }exportar("devoluciones_del_periodo","Devoluciones del período",new String[]{"Fecha","Código","Artículo","Cantidad","Responsable"},filas);
    }
    private void exportarHistorialArticulo(){
        if(datos.articulos.isEmpty()){new Alert(Alert.AlertType.INFORMATION,"No hay artículos para seleccionar.").showAndWait();return;}
        ChoiceDialog<Articulo> selector=new ChoiceDialog<>(datos.articulos.get(0),datos.articulos);
        selector.initOwner(owner);selector.setTitle("Historial de un artículo");selector.setHeaderText("Elegí el artículo");selector.setContentText("Artículo:");
        Optional<Articulo> seleccionado=selector.showAndWait();if(seleccionado.isEmpty())return;
        Articulo articulo=seleccionado.get();
        try{List<String[]> filas=new ArrayList<>();for(HistorialMovimiento m:api.listarHistorialPorArticulo(articulo.getIdArticulo())){
            if(m.getFechaRegistro()==null||!enPeriodo(m.getFechaRegistro().toLocalDate()))continue;
            filas.add(new String[]{VistaUtil.fecha(m.getFechaRegistro()),VistaUtil.tipo(m.getTipoOperacion()),""+VistaUtil.cantidad(m.getCantidad()),m.getUsuario()==null?"":VistaUtil.texto(m.getUsuario().getNombre()),VistaUtil.texto(m.getDescripcionMovimiento())});
        }exportar("historial_"+VistaUtil.texto(articulo.getCodigoInventario()).replaceAll("[^a-zA-Z0-9_-]","_"),
            "Historial · "+VistaUtil.texto(articulo.getNombre()),new String[]{"Fecha","Operación","Unidades","Responsable","Observaciones"},filas);
        }catch(Exception ex){VistaUtil.error("No se pudo obtener el historial del artículo",ex);}
    }
    private void exportarDisponible(){
        List<String[]> filas=new ArrayList<>();for(Articulo a:datos.articulos){
            if(VistaUtil.cantidad(a.getCantidadDisponible())==0)continue;
            filas.add(new String[]{VistaUtil.texto(a.getCodigoInventario()),VistaUtil.texto(a.getNombre()),""+a.getCantidadDisponible(),VistaUtil.texto(a.getEstadoActual())});
        }exportar("stock_disponible","Stock disponible",new String[]{"Código","Artículo","Unidades disponibles","Estado"},filas);
    }
    private void exportar(String nombre,String titulo,String[] encabezados,List<String[]> filas){
        FileChooser fc=new FileChooser();fc.setTitle("Guardar reporte");fc.setInitialFileName(nombre);
        fc.getExtensionFilters().addAll(new FileChooser.ExtensionFilter("Excel (*.xlsx)","*.xlsx"),new FileChooser.ExtensionFilter("PDF (*.pdf)","*.pdf"));
        File archivo=fc.showSaveDialog(owner);if(archivo==null)return;
        try{String ruta=archivo.getAbsolutePath();if(ruta.toLowerCase().endsWith(".pdf"))Exportador.exportarPDF(ruta,titulo,encabezados,filas);
            else{if(!ruta.toLowerCase().endsWith(".xlsx"))ruta+=".xlsx";Exportador.exportarExcel(ruta,titulo,encabezados,filas);}
            new Alert(Alert.AlertType.INFORMATION,"Reporte generado: "+ruta+" ("+filas.size()+" filas)").showAndWait();
        }catch(Exception ex){VistaUtil.error("Error al exportar el reporte",ex);}
    }
}
