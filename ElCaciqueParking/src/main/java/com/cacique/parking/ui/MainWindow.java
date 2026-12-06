package com.cacique.parking.ui;

import com.cacique.parking.exceptions.InvalidDateException;
import com.cacique.parking.exceptions.ParkingException;
import com.cacique.parking.model.*;
import com.cacique.parking.service.ParkingService;
import com.cacique.parking.util.Formats;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;


public class MainWindow {
    @FunctionalInterface
    private interface Action {
        void execute() throws Exception;
    }

    private final ParkingService service;
    private final Stage stage;
    private final BorderPane root = new BorderPane();

    // hora
    private final CheckBox chkComputerTime = new CheckBox("Usar la hora del computador");
    private final TextField txtDateTime = new TextField();

    // entrada
    private final ComboBox<VehicleType> cmbType = new ComboBox<>();
    private final TextField txtEntryPlate = new TextField();
    private final CheckBox chkElectric = new CheckBox("Vehículo eléctrico (convenio con la Alcaldía)");

    // salida / anulación
    private final TextField txtExitPlate = new TextField();
    private final Label lblKwh = new Label("kWh cargados (vacío si no cargó):");
    private final TextField txtKwh = new TextField();

    // cierre
    private final DatePicker dpClosing = new DatePicker(LocalDate.now());

    // estado
    private final TableView<Ticket> table = new TableView<>();
    private final ObservableList<Ticket> rows = FXCollections.observableArrayList();
    private final Label lblCars = new Label();
    private final Label lblMotorcycles = new Label();
    private final Label lblMessage = new Label("Listo.");

    public MainWindow(ParkingService service, Stage stage) {
        this.service = service;
        this.stage = stage;
        build();
        refresh();
    }

    public Parent getRoot() {
        return root;
    }

    public void showLoadWarnings() {
        List<String> warnings = service.getLoadWarnings();
        if (!warnings.isEmpty()) {
            showDialog(Alert.AlertType.WARNING, "Aviso al abrir los archivos", String.join("\n", warnings));
        }
    }



    private void build() {
        Label title = new Label("Parqueadero El Cacique");
        title.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: white;");
        lblCars.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: white;");
        lblMotorcycles.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: white;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(24, title, spacer, lblCars, lblMotorcycles);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(12, 16, 12, 16));
        header.setStyle("-fx-background-color: #1b5e20;");
        root.setTop(header);

        VBox leftPanel = new VBox(10, timeSection(), entrySection(), exitSection(), closingSection());
        leftPanel.setPadding(new Insets(12));
        leftPanel.setPrefWidth(430);
        ScrollPane scroll = new ScrollPane(leftPanel);
        scroll.setFitToWidth(true);
        root.setLeft(scroll);

        root.setCenter(buildTable());

        lblMessage.setWrapText(true);
        lblMessage.setPadding(new Insets(8, 16, 8, 16));
        lblMessage.setMaxWidth(Double.MAX_VALUE);
        root.setBottom(lblMessage);
    }

    private Node timeSection() {
        txtDateTime.setPromptText("dd/MM/yyyy HH:mm");
        chkComputerTime.setSelected(true);
        txtDateTime.setDisable(true);
        chkComputerTime.selectedProperty().addListener((obs, before, useComputerTime) -> {
            txtDateTime.setDisable(useComputerTime);
            if (!useComputerTime && txtDateTime.getText().isBlank()) {
                txtDateTime.setText(Formats.dateTime(currentTime()));
            }
        });
        return section("Fecha y hora del movimiento", new VBox(6, chkComputerTime, txtDateTime));
    }

    private Node entrySection() {
        cmbType.setItems(FXCollections.observableArrayList(VehicleType.values()));
        cmbType.getSelectionModel().select(VehicleType.CAR);
        cmbType.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(VehicleType t) { return t == null ? "" : t.label(); }
            @Override public VehicleType fromString(String s) { return null; }
        });
        txtEntryPlate.setPromptText("Ej. ABC-123 o abc12d");

        cmbType.valueProperty().addListener((obs, a, type) -> updateAgreementOption());
        updateAgreementOption();

        Button button = new Button("Registrar entrada");
        button.setDefaultButton(false);
        button.setOnAction(e -> execute(this::registerEntry));

        GridPane g = createGrid();
        g.addRow(0, new Label("Tipo:"), cmbType);
        g.addRow(1, new Label("Placa:"), txtEntryPlate);
        g.add(chkElectric, 0, 2, 2, 1);
        g.add(button, 0, 3, 2, 1);
        return section("Registrar entrada", g);
    }

    private Node exitSection() {
        txtExitPlate.setPromptText("Placa del vehículo que sale");
        txtKwh.setPromptText("Ej. 12.5 o 12,5");
        txtExitPlate.textProperty().addListener((obs, a, b) -> updateKwhField());
        updateKwhField();

        Button btnExit = new Button("Calcular bill y registrar salida");
        btnExit.setOnAction(e -> execute(this::registerExit));
        Button btnVoid = new Button("Anular registro");
        btnVoid.setOnAction(e -> execute(this::voidTicket));

        GridPane g = createGrid();
        g.addRow(0, new Label("Placa:"), txtExitPlate);
        g.add(lblKwh, 0, 1);
        g.add(txtKwh, 1, 1);
        g.add(new HBox(8, btnExit, btnVoid), 0, 2, 2, 1);
        Label helpText = new Label("Puede elegir el vehículo en la tabla de la derecha.");
        helpText.setStyle("-fx-text-fill: #555;");
        g.add(helpText, 0, 3, 2, 1);
        return section("Salida y anulación", g);
    }

    private Node closingSection() {
        Button button = new Button("Generar cierre de caja");
        button.setOnAction(e -> execute(this::generateClosing));
        GridPane g = createGrid();
        g.addRow(0, new Label("Día:"), dpClosing);
        g.add(button, 0, 1, 2, 1);
        return section("Cierre de caja", g);
    }

    private Node buildTable() {
        table.setItems(rows);
        table.setPlaceholder(new Label("No hay vehículos adentro."));
        table.getColumns().add(column("Recibo", 90, t -> t.getId()));
        table.getColumns().add(column("Placa", 100, t -> t.getVehicle().getPlate().getValue()));
        table.getColumns().add(column("Tipo", 110, t -> t.getVehicle().getType().label()));
        table.getColumns().add(column("Eléctrico", 80, t -> t.getVehicle().isElectric() ? "Sí" : "No"));
        table.getColumns().add(column("Ingreso", 150, t -> Formats.dateTime(t.getEntryTime())));
        table.getSelectionModel().selectedItemProperty().addListener((obs, a, t) -> {
            if (t != null) txtExitPlate.setText(t.getVehicle().getPlate().getValue());
        });
        Label title = new Label("Vehículos adentro");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        VBox box = new VBox(8, title, table);
        VBox.setVgrow(table, Priority.ALWAYS);
        box.setPadding(new Insets(12));
        return box;
    }



    private void registerEntry() throws Exception {
        LocalDateTime moment = moment();
        Ticket t = service.registerEntry(cmbType.getValue(), txtEntryPlate.getText(),
                chkElectric.isVisible() && chkElectric.isSelected(), moment);
        txtEntryPlate.clear();
        chkElectric.setSelected(false);
        refresh();
        showSuccess("Entrada registrada: recibo " + t.getId() + " - " + t.getVehicle().getPlate() + ".");
    }

    private void registerExit() throws Exception {
        LocalDateTime moment = moment();
        String kwh = txtKwh.isVisible() ? txtKwh.getText() : "";
        Bill bill = service.calculateExit(txtExitPlate.getText(), moment, kwh);

        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION, bill.detail(), new ButtonType("Cobrar y registrar salida", ButtonBar.ButtonData.OK_DONE), ButtonType.CANCEL);
        dialog.initOwner(stage);
        dialog.setTitle("Detalle de la bill");
        dialog.setHeaderText("Total a pagar: " + Formats.money(bill.total()));
        dialog.getDialogPane().setMinWidth(480);
        Optional<ButtonType> r = dialog.showAndWait();
        if (r.isEmpty() || r.get().getButtonData() != ButtonBar.ButtonData.OK_DONE) {
            showSuccess("Salida cancelada: no se registró nada.");
            return;
        }
        service.registerExit(txtExitPlate.getText(), moment, kwh);
        txtExitPlate.clear();
        txtKwh.clear();
        refresh();
        showSuccess("Salida registrada. Recibo " + bill.receipt() + ", total cobrado " + Formats.money(bill.total()) + ".");
    }

    private void voidTicket() throws Exception {
        LocalDateTime moment = moment();
        Optional<Ticket> t = service.findActive(txtExitPlate.getText());
        if (t.isPresent()) {
            Alert dialog = new Alert(Alert.AlertType.CONFIRMATION,
                    "Se anulará el recibo " + t.get().getId() + " de " + t.get().getVehicle().getPlate()
                            + ".\nSe libera el puesto y no se cobra nada.", ButtonType.OK, ButtonType.CANCEL);
            dialog.initOwner(stage);
            dialog.setHeaderText("¿Anular este registro?");
            if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
                showSuccess("Anulación cancelada.");
                return;
            }
        }
        Ticket voided = service.voidTicket(txtExitPlate.getText(), moment);
        txtExitPlate.clear();
        txtKwh.clear();
        refresh();
        showSuccess("Registro anulado: recibo " + voided.getId() + ". Puesto liberado.");
    }

    private void generateClosing() throws Exception {
        LocalDate day = dpClosing.getValue();
        CashClosing summary = service.calculateClosing(day);
        Path file = service.generateClosing(day);
        StringBuilder sb = new StringBuilder();
        for (VehicleType vehicleType : VehicleType.values()) {
            CashClosing.Summary r = summary.byType().get(vehicleType);
            sb.append(vehicleType.label()).append(": ").append(r.quantity()).append(" vehículos, ").append(Formats.money(r.amount())).append('\n');
        }
        sb.append("Energía: ").append(Formats.kwh(summary.totalKwhTenths())).append(" kWh, ")
          .append(Formats.money(summary.energyAmount())).append(" (ya incluida en los valores)\n");
        sb.append("TOTAL: ").append(summary.totalQuantity()).append(" vehículos, ").append(Formats.money(summary.totalAmount()));
        sb.append("\n\nArchivo: ").append(file.toAbsolutePath());
        showDialog(Alert.AlertType.INFORMATION, "Cierre de caja " + Formats.DATE.format(day), sb.toString());
        showSuccess("Cierre de caja generado: " + file.getFileName());
    }



    /** Ejecuta una acción; cualquier error se muestra como mensaje y la aplicación sigue abierta. */
    private void execute(Action action) {
        try {
            action.execute();
        } catch (ParkingException e) {
            showError(e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            showError("Ocurrió un error inesperado: " + e.getMessage());
        }
    }

    private LocalDateTime currentTime() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
    }

    private LocalDateTime moment() throws InvalidDateException {
        if (chkComputerTime.isSelected()) {
            return currentTime();
        }
        return Formats.parseDateTime(txtDateTime.getText());
    }

    private void updateAgreementOption() {
        boolean allowed = cmbType.getValue() != VehicleType.PICKUP;
        chkElectric.setVisible(allowed);
        chkElectric.setManaged(allowed);
        if (!allowed) chkElectric.setSelected(false);
    }


    private void updateKwhField() {
        boolean electric = service.findActive(txtExitPlate.getText())
                .map(t -> t.getVehicle().isElectric()).orElse(false);
        lblKwh.setVisible(electric);
        lblKwh.setManaged(electric);
        txtKwh.setVisible(electric);
        txtKwh.setManaged(electric);
        if (!electric) txtKwh.clear();
    }

    private void refresh() {
        rows.setAll(service.vehiclesInside());
        lblCars.setText("Puestos libres de carros: " + service.freeSpots(SpotGroup.CARS) + " de " + SpotGroup.CARS.getCapacity());
        lblMotorcycles.setText("Puestos libres de motos: " + service.freeSpots(SpotGroup.MOTORCYCLES) + " de " + SpotGroup.MOTORCYCLES.getCapacity());
        updateKwhField();
    }

    private void showSuccess(String message) {
        lblMessage.setStyle("-fx-text-fill: #1b5e20; -fx-font-weight: bold;");
        lblMessage.setText(message);
    }

    private void showError(String message) {
        lblMessage.setStyle("-fx-text-fill: #b71c1c; -fx-font-weight: bold;");
        lblMessage.setText(message);
        showDialog(Alert.AlertType.ERROR, "No se pudo completar la operación", message);
    }

    private void showDialog(Alert.AlertType type, String title, String text) {
        Alert a = new Alert(type, text, ButtonType.OK);
        a.initOwner(stage);
        a.setTitle(title);
        a.setHeaderText(title);
        a.getDialogPane().setMinWidth(460);
        a.showAndWait();
    }

    private static GridPane createGrid() {
        GridPane g = new GridPane();
        g.setHgap(8);
        g.setVgap(8);
        ColumnConstraints c0 = new ColumnConstraints();
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setHgrow(Priority.ALWAYS);
        g.getColumnConstraints().addAll(c0, c1);
        return g;
    }

    private static Node section(String title, Node content) {
        TitledPane p = new TitledPane(title, content);
        p.setCollapsible(false);
        return p;
    }

    private static TableColumn<Ticket, String> column(String title, double width, java.util.function.Function<Ticket, String> amount) {
        TableColumn<Ticket, String> c = new TableColumn<>(title);
        c.setPrefWidth(width);
        c.setCellValueFactory(f -> new ReadOnlyStringWrapper(amount.apply(f.getValue())));
        return c;
    }
}
