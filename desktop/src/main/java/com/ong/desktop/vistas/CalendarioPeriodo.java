package com.ong.desktop.vistas;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.time.*;
import java.time.format.TextStyle;
import java.util.*;

/** Selector inclusivo de rango: primer clic inicia, segundo clic finaliza. */
public class CalendarioPeriodo extends VBox {
    private final DatePicker desde = new DatePicker();
    private final DatePicker hasta = new DatePicker();
    private final VBox meses = new VBox(8);
    private final Label periodo = new Label("Todos los días");
    private YearMonth visible = YearMonth.now();
    private Set<LocalDate> diasConMovimiento = Set.of();
    private Runnable alCambiar = () -> {};
    private boolean sincronizando;

    public CalendarioPeriodo() {
        super(12);
        setPadding(new Insets(15)); setStyle(VistaUtil.TARJETA);
        Label titulo = new Label("Calendario de movimientos");
        titulo.setStyle("-fx-font-size:16px;-fx-font-weight:bold;-fx-text-fill:#652a4f;");
        Label ayuda = new Label("Elegí el inicio y el fin del período. También podés hacer dos clics en el calendario (por ejemplo, del 12 al 20).");
        ayuda.setWrapText(true); ayuda.setStyle("-fx-text-fill:#756573;-fx-font-size:12px;");
        desde.setPromptText("Fecha inicial"); hasta.setPromptText("Fecha final");
        desde.setPrefWidth(150); hasta.setPrefWidth(150);
        desde.valueProperty().addListener((o,a,b)->cambioManual());
        hasta.valueProperty().addListener((o,a,b)->cambioManual());
        VBox controles = new VBox(6,new Label("Desde"),desde,new Label("Hasta"),hasta);
        Button hoy = boton("Hoy", () -> asignar(LocalDate.now(),LocalDate.now()));
        Button siete = boton("Últimos 7 días", () -> asignar(LocalDate.now().minusDays(6),LocalDate.now()));
        Button treinta = boton("Últimos 30 días", () -> asignar(LocalDate.now().minusDays(29),LocalDate.now()));
        Button todos = boton("Sin límite", () -> asignar(null,null));
        FlowPane accesos = new FlowPane(7,7,hoy,siete,treinta,todos);
        periodo.setStyle("-fx-font-weight:bold;-fx-text-fill:#862b5c;");
        getChildren().addAll(titulo,ayuda,controles,accesos,meses,periodo);
        reconstruir();
    }
    private Button boton(String nombre,Runnable accion){Button b=new Button(nombre);b.setStyle("-fx-background-color:#f5e5ef;-fx-text-fill:#79264f;-fx-background-radius:7;-fx-padding:6px 9px;");b.setOnAction(e->accion.run());return b;}
    public LocalDate desde(){return desde.getValue();}
    public LocalDate hasta(){return hasta.getValue();}
    public void setAlCambiar(Runnable callback){alCambiar= callback==null?()->{}:callback;}
    public void setDiasConMovimiento(Collection<LocalDate> dias){diasConMovimiento=new HashSet<>(dias);reconstruir();}
    public boolean incluye(LocalDate dia){ if(dia==null)return false; LocalDate a=desde(),b=hasta();return (a==null||!dia.isBefore(a))&&(b==null||!dia.isAfter(b)); }
    public void asignar(LocalDate inicio,LocalDate fin) {
        sincronizando=true;
        if (inicio!=null && fin!=null && inicio.isAfter(fin)){LocalDate tmp=inicio;inicio=fin;fin=tmp;}
        desde.setValue(inicio);hasta.setValue(fin); sincronizando=false;
        if(inicio!=null)visible=YearMonth.from(inicio);
        actualizar();
    }
    private void cambioManual(){if(sincronizando)return; actualizar();}
    private void click(LocalDate fecha) {
        LocalDate a=desde(),b=hasta();
        if(a==null || b!=null){asignar(fecha,null);}else{asignar(a,fecha);}
    }
    private void actualizar(){
        LocalDate a=desde(),b=hasta();
        if(a!=null&&b!=null&&a.isAfter(b)){periodo.setText("La fecha inicial debe ser anterior a la final");}
        else if(a==null&&b==null) periodo.setText("Mostrando todos los movimientos");
        else periodo.setText("Período: "+(a==null?"inicio":a)+" al "+(b==null?"sin fecha final":b));
        reconstruir();alCambiar.run();
    }
    private void reconstruir() {
        meses.getChildren().clear();
        HBox titulo = new HBox(8); titulo.setAlignment(Pos.CENTER_LEFT);
        Button anterior=boton("‹",()->{visible=visible.minusMonths(1);reconstruir();});
        Button siguiente=boton("›",()->{visible=visible.plusMonths(1);reconstruir();});
        Label mes = new Label(visible.getMonth().getDisplayName(TextStyle.FULL,new Locale("es","UY"))+" "+visible.getYear());
        mes.setStyle("-fx-font-weight:bold;-fx-text-fill:#51233f;");
        Region espacio=new Region();HBox.setHgrow(espacio,Priority.ALWAYS);
        titulo.getChildren().addAll(anterior,mes,espacio,siguiente);
        GridPane grilla=new GridPane();grilla.setHgap(4);grilla.setVgap(4);
        String[] dias={"L","M","X","J","V","S","D"};
        for(int c=0;c<7;c++){Label l=new Label(dias[c]);l.setAlignment(Pos.CENTER);l.setMinWidth(32);l.setStyle("-fx-font-weight:bold;-fx-text-fill:#8b7484;");grilla.add(l,c,0);}
        int offset=visible.atDay(1).getDayOfWeek().getValue()-1;
        for(int dia=1;dia<=visible.lengthOfMonth();dia++){
            LocalDate d=visible.atDay(dia);Button b=new Button(""+dia);b.setPrefSize(34,32);b.setMinSize(30,32);
            boolean enRango=incluye(d) && (desde()!=null || hasta()!=null);
            boolean extremo=d.equals(desde())||d.equals(hasta());
            boolean tiene=diasConMovimiento.contains(d);
            String color=extremo?"#a62e70":enRango?"#f2c8df":tiene?"#fae1ef":"#f7f5f7";
            String texto=extremo?"white":enRango?"#602645":"#625665";
            b.setStyle("-fx-background-color:"+color+";-fx-text-fill:"+texto+";-fx-font-weight:"+(tiene||extremo?"bold":"normal")+";-fx-background-radius:7px;-fx-padding:4px;");
            b.setTooltip(new Tooltip(d.toString()+(tiene?" · Con movimientos":"")));
            b.setOnAction(e->click(d));
            grilla.add(b,(offset+dia-1)%7,(offset+dia-1)/7+1);
        }
        meses.getChildren().addAll(titulo,grilla);
    }
}
