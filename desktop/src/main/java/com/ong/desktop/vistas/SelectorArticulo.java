package com.ong.desktop.vistas;
import com.ong.desktop.modelos.Articulo;
import javafx.beans.property.*;
import javafx.collections.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.*;
public final class SelectorArticulo extends VBox {
    private final ObservableList<Articulo> items=FXCollections.observableArrayList();
    private final ObjectProperty<Articulo> valor=new SimpleObjectProperty<>();
    private final TextField buscar=new TextField();private final ListView<Articulo> resultados=new ListView<>();private boolean cambiando;
    public SelectorArticulo(){super(5);buscar.setPromptText("Buscar código, descripción, marca o modelo");resultados.setPrefHeight(110);resultados.setVisible(false);resultados.setManaged(false);buscar.textProperty().addListener((o,a,b)->{if(!cambiando){valor.set(null);filtrar();}});resultados.setOnMouseClicked(e->{if(resultados.getSelectionModel().getSelectedItem()!=null)setValue(resultados.getSelectionModel().getSelectedItem());});resultados.setOnKeyPressed(e->{if(e.getCode()==javafx.scene.input.KeyCode.ENTER&&resultados.getSelectionModel().getSelectedItem()!=null)setValue(resultados.getSelectionModel().getSelectedItem());});buscar.setOnAction(e->{if(resultados.getItems().size()==1)setValue(resultados.getItems().get(0));else resultados.requestFocus();});getChildren().addAll(buscar,resultados);}
    public ObservableList<Articulo> getItems(){return items;}public ObjectProperty<Articulo> valueProperty(){return valor;}public Articulo getValue(){return valor.get();}
    public void setValue(Articulo a){valor.set(a);cambiando=true;buscar.setText(a==null?"":a.toString());cambiando=false;resultados.setVisible(false);resultados.setManaged(false);}
    public static boolean coincide(Articulo a,String texto){return java.util.stream.Stream.of(a.getNombre(),a.getCodigoInventario(),a.getDescripcion(),a.getMarca(),a.getModelo(),a.getNumeroSerie(),a.getObservaciones(),a.getProcedencia(),a.getCategoriaNombre(),a.getUbicacionNombre()).map(SelectorTercero::normal).anyMatch(v->v.contains(SelectorTercero.normal(texto)));}
    private void filtrar(){String q=buscar.getText().trim();resultados.getItems().setAll(q.isEmpty()?List.of():items.stream().filter(a->coincide(a,q)).limit(40).toList());resultados.setVisible(!q.isEmpty());resultados.setManaged(!q.isEmpty());}
}
