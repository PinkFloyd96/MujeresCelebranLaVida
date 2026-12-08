package com.ong.desktop.vistas;
import com.ong.desktop.modelos.Entidad;
import com.ong.desktop.servicios.ApiServicio;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.collections.*;
import javafx.stage.Stage;
import java.util.*;
public final class SelectorTercero extends VBox {
    private final ObservableList<Entidad> items=FXCollections.observableArrayList();
    private final TextField buscar=new TextField();
    private final ListView<Entidad> resultados=new ListView<>();
    private final Label elegido=new Label("Sin tercero seleccionado");
    private Entidad valor; private boolean cambiando;
    public SelectorTercero(Stage owner,ApiServicio api) {
        super(5); buscar.setPromptText("Nombre o cédula");
        Button nuevo=new Button("+ Registrar tercero"), editar=new Button("Completar / editar");
        HBox fila=new HBox(5,buscar,nuevo);if(ApiServicio.puedeEditarTerceros())fila.getChildren().add(editar); HBox.setHgrow(buscar,Priority.ALWAYS);
        resultados.setPrefHeight(120); resultados.setMaxHeight(120); resultados.setVisible(false); resultados.setManaged(false);
        resultados.setCellFactory(v->new ListCell<>(){protected void updateItem(Entidad t,boolean empty){super.updateItem(t,empty);setText(empty||t==null?null:t.getNombreCompleto());}});
        buscar.textProperty().addListener((o,a,b)->{if(!cambiando){valor=null;elegido.setText("Sin tercero seleccionado");filtrar();}});
        resultados.setOnMouseClicked(e->{if(resultados.getSelectionModel().getSelectedItem()!=null)setValue(resultados.getSelectionModel().getSelectedItem());});
        resultados.setOnKeyPressed(e->{if(e.getCode()==javafx.scene.input.KeyCode.ENTER&&resultados.getSelectionModel().getSelectedItem()!=null)setValue(resultados.getSelectionModel().getSelectedItem());});
        buscar.setOnAction(e->{if(resultados.getItems().size()==1)setValue(resultados.getItems().get(0));else resultados.requestFocus();});
        nuevo.setOnAction(e->FormularioEntidad.mostrar(owner,null,t->{try{Entidad guardado=api.crearEntidad(t);items.add(guardado);setValue(guardado);}catch(Exception ex){throw new IllegalStateException(VistaUtil.mensajeError(ex),ex);}}));
        editar.setOnAction(e->{if(valor==null){new Alert(Alert.AlertType.INFORMATION,"Seleccioná un tercero.").showAndWait();return;}FormularioEntidad.mostrar(owner,valor,t->{try{Entidad guardado=api.actualizarEntidad(t.getIdEntidad(),t);items.removeIf(x->Objects.equals(x.getIdEntidad(),guardado.getIdEntidad()));items.add(guardado);setValue(guardado);}catch(Exception ex){throw new IllegalStateException(VistaUtil.mensajeError(ex),ex);}});});
        getChildren().addAll(fila,elegido,resultados);
    }
    public ObservableList<Entidad> getItems(){return items;}
    public Entidad getValue(){return valor;}
    public void setPromptText(String s){buscar.setPromptText(s+" (nombre o cédula)");}
    public void setValue(Entidad t){valor=t;cambiando=true;buscar.setText(t==null?"":t.getNombreCompleto());cambiando=false;elegido.setText(t==null?"Sin tercero seleccionado":"Seleccionado: "+t.getNombreCompleto()+" · CI "+Objects.toString(t.getDocumentoIdentidad(),"pendiente"));resultados.setVisible(false);resultados.setManaged(false);}
    public static boolean coincide(Entidad t,String q){String s=normal(q);String dig=q.replaceAll("[^0-9]","");return normal(t.getNombreCompleto()).contains(s)||(!dig.isEmpty()&&Objects.toString(t.getDocumentoIdentidad(),"").replaceAll("[^0-9]","").contains(dig));}
    static String normal(String s){return java.text.Normalizer.normalize(Objects.toString(s,""),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).trim();}
    private void filtrar(){String q=buscar.getText().trim();resultados.getItems().setAll(q.isEmpty()?List.of():items.stream().filter(t->coincide(t,q)).sorted(Comparator.comparing(t->Objects.toString(t.getNombreCompleto(),""),String.CASE_INSENSITIVE_ORDER)).limit(30).toList());resultados.setVisible(!q.isEmpty());resultados.setManaged(!q.isEmpty());}
}
