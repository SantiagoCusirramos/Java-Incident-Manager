package com.incidentmanager;

import com.incidentmanager.util.ConexionBD;
import com.incidentmanager.view.LoginView;
import javafx.application.Application;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {
        ConexionBD.inicializarBaseDatos();
        LoginView loginView = new LoginView();
        loginView.mostrar(primaryStage);
    }

    @Override
    public void stop() {
        ConexionBD.cerrarPool();
    }

    public static void main(String[] args) {
        launch(args);
    }
}


