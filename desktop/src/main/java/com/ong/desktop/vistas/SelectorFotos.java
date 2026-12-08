package com.ong.desktop.vistas;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import java.io.File;
import java.util.*;
import com.ong.desktop.servicios.ApiServicio;
public final class SelectorFotos extends VBox {
    private final ListView<File> lista=new ListView<>();
    public SelectorFotos(Stage owner){
        super(5);lista.setPrefHeight(74);lista.setPlaceholder(new Label("Sin fotografías (opcional)"));lista.setCellFactory(v->new ListCell<>(){protected void updateItem(File f,boolean vacio){super.updateItem(f,vacio);setText(vacio||f==null?null:f.getName());}});
        Button agregar=new Button("Añadir imágenes…"),quitar=new Button("Quitar seleccionada");
        agregar.setOnAction(e->{FileChooser fc=new FileChooser();fc.setTitle("Seleccionar fotografías");fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imágenes JPG y PNG","*.jpg","*.jpeg","*.png"));List<File> archivos=fc.showOpenMultipleDialog(owner);if(archivos!=null)for(File f:archivos){if(f.length()<1||f.length()>4*1024*1024||new javafx.scene.image.Image(f.toURI().toString()).isError()){new Alert(Alert.AlertType.WARNING,"Imagen inválida o superior a 4 MB: "+f.getName()).showAndWait();continue;}if(!lista.getItems().contains(f))lista.getItems().add(f);}});
        quitar.setOnAction(e->lista.getItems().remove(lista.getSelectionModel().getSelectedItem()));getChildren().addAll(new HBox(6,agregar,quitar),lista);
    }
    public List<File> archivos(){return List.copyOf(lista.getItems());}
    public void limpiar(){lista.getItems().clear();}
    public static void subir(ApiServicio api,int id,List<File> archivos){List<String> fallos=new ArrayList<>();for(File f:archivos)try{api.guardarFotografiaArticulo(id,f.getAbsolutePath());}catch(Exception ex){fallos.add(f.getName());}if(!fallos.isEmpty())new Alert(Alert.AlertType.WARNING,"La operación se guardó. No se pudieron adjuntar estas imágenes: "+String.join(", ",fallos)+". Podés agregarlas después desde Inventario.").showAndWait();}
}
