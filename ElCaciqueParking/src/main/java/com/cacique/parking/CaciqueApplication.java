package com.cacique.parking;

import com.cacique.parking.exceptions.FileAccessException;
import com.cacique.parking.persistence.ClosingFileRepository;
import com.cacique.parking.persistence.CsvTicketRepository;
import com.cacique.parking.service.ParkingService;
import com.cacique.parking.ui.MainWindow;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;

import java.nio.file.Path;


public class CaciqueApplication extends Application {

    @Override
    public void start(Stage stage) {

        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            throwable.printStackTrace();
            Platform.runLater(() -> new Alert(Alert.AlertType.ERROR,
                    "Ocurrió un error inesperado, pero la aplicación sigue funcionando:\n" + throwable, ButtonType.OK).showAndWait());
        });

        Path folder = Path.of("datos");
        ParkingService service;
        try {
            service = new ParkingService(new CsvTicketRepository(folder), new ClosingFileRepository(folder));
        } catch (FileAccessException e) {
            new Alert(Alert.AlertType.ERROR, "No se pudieron abrir los archivos de datos:\n" + e.getMessage(), ButtonType.OK).showAndWait();
            Platform.exit();
            return;
        }

        MainWindow window = new MainWindow(service, stage);
        stage.setTitle("Parqueadero El Cacique");
        stage.setScene(new Scene(window.getRoot(), 1080, 720));
        stage.setMinWidth(980);
        stage.setMinHeight(640);
        stage.show();
        window.showLoadWarnings();
    }
}
