package ru.javalaboratory1.lab.ui;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Separator;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import ru.javalaboratory1.lab.Main;
import ru.javalaboratory1.lab.cli.InputParser;
import ru.javalaboratory1.lab.domain.Reagent;
import ru.javalaboratory1.lab.domain.ReagentBatch;
import ru.javalaboratory1.lab.domain.StockMove;
import ru.javalaboratory1.lab.repository.Database;
import ru.javalaboratory1.lab.repository.DatabaseException;
import ru.javalaboratory1.lab.repository.ReagentBatchRepository;
import ru.javalaboratory1.lab.repository.ReagentRepository;
import ru.javalaboratory1.lab.repository.StockMoveRepository;
import ru.javalaboratory1.lab.repository.UserRepository;
import ru.javalaboratory1.lab.service.LabService;
import ru.javalaboratory1.lab.service.ReagentBatchService;
import ru.javalaboratory1.lab.service.ReagentService;
import ru.javalaboratory1.lab.service.StockMoveService;
import ru.javalaboratory1.lab.service.UserService;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

/**
 * Главное окно JavaFX, вариант master-detail.
 *
 * При запуске:
 *   1) подключаемся к БД (если не удалось — Alert и выход);
 *   2) показываем окно входа {@link LoginWindow};
 *   3) только после успешного входа открываем master-detail.
 *
 * Список не обновляется автоматически. Кнопка «Обновить» перечитывает
 * данные из БД через сервис и перерисовывает.
 *
 * Кнопки Изменить/Архивировать/Удалить активны только если выбранный
 * объект принадлежит текущему пользователю (правило «только свой» —
 * единое и для CLI, и для UI).
 */
public class MainApp extends Application {

    private static final String REAGENTS = "Реактивы";
    private static final String BATCHES = "Партии";
    private static final String MOVES = "Движения";

    private UserService userService;
    private ReagentService reagentService;
    private ReagentBatchService batchService;
    private StockMoveService moveService;
    private LabService labService;

    private Stage stage;
    private ChoiceBox<String> entityBox;
    private ListView<Object> masterList;
    private TextArea detailArea;
    private Label statusLabel;
    private Label userLabel;
    private Button addButton;
    private Button editButton;
    private Button archiveButton;
    private Button deleteButton;
    private Button saveButton;
    private Button logoutButton;

    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;

        // 1. Инициализация БД и сервисов.
        try {
            Database db = new Database(Main.CONFIG_FILE);
            db.verifyConnection();

            UserRepository userRepo = new UserRepository(db);
            ReagentRepository reagentRepo = new ReagentRepository(db);
            ReagentBatchRepository batchRepo = new ReagentBatchRepository(db);
            StockMoveRepository moveRepo = new StockMoveRepository(db);

            this.userService = new UserService(userRepo);
            this.reagentService = new ReagentService(userService, reagentRepo);
            this.batchService = new ReagentBatchService(reagentService, userService, batchRepo);
            this.moveService = new StockMoveService(batchService, userService, moveRepo);
            this.labService = new LabService(reagentService, batchService, moveService);
        } catch (DatabaseException e) {
            UiAlerts.error("Ошибка: " + e.getMessage());
            Platform.exit();
            return;
        }

        // 2. Окно входа.
        boolean loggedIn = new LoginWindow(userService).showAndWait();
        if (!loggedIn) {
            Platform.exit();
            return;
        }

        // 3. Главное окно.
        try {
            reagentService.reload();
            batchService.reload();
            moveService.reload();
        } catch (DatabaseException e) {
            UiAlerts.error("Ошибка: " + e.getMessage());
            Platform.exit();
            return;
        }

        buildMainScene();
        primaryStage.show();
        refresh();
    }

    private void buildMainScene() {
        entityBox = new ChoiceBox<>();
        entityBox.getItems().addAll(REAGENTS, BATCHES, MOVES);
        entityBox.setValue(REAGENTS);

        Button refreshButton = new Button("Обновить");
        addButton = new Button("Добавить");
        editButton = new Button("Изменить");
        archiveButton = new Button("Архивировать партию");
        deleteButton = new Button("Удалить");
        saveButton = new Button("Экспорт в XML...");
        logoutButton = new Button("Выйти");
        userLabel = new Label();

        ToolBar toolBar = new ToolBar(
                new Label("Сущность:"), entityBox,
                new Separator(), refreshButton,
                new Separator(), addButton, editButton, archiveButton, deleteButton,
                new Separator(), saveButton,
                new Separator(), userLabel, logoutButton);

        masterList = new ListView<>();
        masterList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Object item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : formatRow(item));
            }
        });

        detailArea = new TextArea();
        detailArea.setEditable(false);
        detailArea.setWrapText(true);

        SplitPane splitPane = new SplitPane(masterList, detailArea);
        splitPane.setDividerPositions(0.45);

        statusLabel = new Label("Готово.");
        HBox statusBar = new HBox(statusLabel);
        statusBar.setPadding(new Insets(5, 10, 5, 10));

        BorderPane root = new BorderPane();
        root.setTop(toolBar);
        root.setCenter(splitPane);
        root.setBottom(statusBar);

        refreshButton.setOnAction(e -> refresh());
        entityBox.valueProperty().addListener((obs, oldValue, newValue) -> refresh());
        masterList.getSelectionModel().selectedItemProperty()
                .addListener((obs, oldValue, newValue) -> {
                    showDetail(newValue);
                    updateButtons();
                });
        addButton.setOnAction(e -> onAdd());
        editButton.setOnAction(e -> onEdit());
        archiveButton.setOnAction(e -> onArchive());
        deleteButton.setOnAction(e -> onDelete());
        saveButton.setOnAction(e -> onSave());
        logoutButton.setOnAction(e -> onLogout());

        updateUserLabel();
        Scene scene = new Scene(root, 920, 560);
        stage.setScene(scene);
        stage.setTitle("Учёт реактивов и склада — ЛР3");
    }

    private void updateUserLabel() {
        if (userService.isAuthenticated()) {
            userLabel.setText("Пользователь: " + userService.getCurrentUser().getLogin());
        } else {
            userLabel.setText("Не авторизован");
        }
    }

    // ---------- Master-detail ----------

    /** Перечитывает данные выбранной сущности из БД и перерисовывает список. */
    private void refresh() {
        try {
            String entity = entityBox.getValue();
            List<?> items;
            if (REAGENTS.equals(entity)) {
                reagentService.reload();
                items = reagentService.listAll();
            } else if (BATCHES.equals(entity)) {
                batchService.reload();
                items = batchService.listAll();
            } else {
                moveService.reload();
                items = moveService.listAll();
            }
            masterList.getItems().setAll(items);
            masterList.getSelectionModel().clearSelection();
            showDetail(null);
            updateButtons();
            statusLabel.setText("Список обновлён: " + entity + " (" + items.size() + ")");
        } catch (DatabaseException e) {
            UiAlerts.error("Ошибка: " + e.getMessage());
            statusLabel.setText("Не удалось обновить список.");
        }
    }

    private void showDetail(Object item) {
        detailArea.setText(item == null ? "" : formatDetail(item));
    }

    private void updateButtons() {
        String entity = entityBox.getValue();
        Object selected = masterList.getSelectionModel().getSelectedItem();
        boolean own = selected != null && userService.isOwner(ownerOf(selected));
        editButton.setDisable(MOVES.equals(entity) || selected == null || !own);
        archiveButton.setDisable(!BATCHES.equals(entity) || selected == null || !own);
        deleteButton.setDisable(selected == null || !own);
    }

    private String ownerOf(Object item) {
        if (item instanceof Reagent r) return r.getOwnerUsername();
        if (item instanceof ReagentBatch b) return b.getOwnerUsername();
        if (item instanceof StockMove m) return m.getOwnerUsername();
        return null;
    }

    // ---------- Действия пользователя ----------

    private void onAdd() {
        String entity = entityBox.getValue();
        boolean changed;
        try {
            if (REAGENTS.equals(entity)) {
                changed = new ReagentDialog(reagentService, null).execute();
            } else if (BATCHES.equals(entity)) {
                List<Reagent> reagents = reagentService.listAll();
                if (reagents.isEmpty()) {
                    UiAlerts.info("Сначала добавьте хотя бы один реактив.");
                    return;
                }
                changed = new BatchDialog(batchService, reagents).execute();
            } else {
                List<ReagentBatch> batches = batchService.listAll();
                if (batches.isEmpty()) {
                    UiAlerts.info("Сначала добавьте хотя бы одну партию.");
                    return;
                }
                changed = new MoveDialog(moveService, batches).execute();
            }
        } catch (RuntimeException e) {
            UiAlerts.error("Ошибка: " + safeMessage(e));
            return;
        }
        if (changed) {
            statusLabel.setText("Объект добавлен. Нажмите «Обновить», чтобы увидеть изменения.");
        }
    }

    private void onEdit() {
        Object selected = masterList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        if (!userService.isOwner(ownerOf(selected))) {
            UiAlerts.error("Ошибка: у вас нет прав на изменение этого объекта");
            return;
        }
        boolean changed = false;
        try {
            if (selected instanceof Reagent reagent) {
                changed = new ReagentDialog(reagentService, reagent).execute();
            } else if (selected instanceof ReagentBatch batch) {
                changed = new BatchEditDialog(batchService, batch).execute();
            }
        } catch (RuntimeException e) {
            UiAlerts.error("Ошибка: " + safeMessage(e));
            return;
        }
        if (changed) {
            statusLabel.setText("Объект изменён. Нажмите «Обновить», чтобы увидеть изменения.");
        }
    }

    private void onArchive() {
        Object selected = masterList.getSelectionModel().getSelectedItem();
        if (!(selected instanceof ReagentBatch batch)) {
            return;
        }
        if (!userService.isOwner(batch.getOwnerUsername())) {
            UiAlerts.error("Ошибка: у вас нет прав на изменение этого объекта");
            return;
        }
        try {
            batchService.archive(batch.getId());
            statusLabel.setText("Партия #" + batch.getId()
                    + " архивирована. Нажмите «Обновить», чтобы увидеть изменения.");
        } catch (RuntimeException e) {
            UiAlerts.error("Ошибка: " + safeMessage(e));
        }
    }

    private void onDelete() {
        Object selected = masterList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        if (!userService.isOwner(ownerOf(selected))) {
            UiAlerts.error("Ошибка: у вас нет прав на изменение этого объекта");
            return;
        }
        try {
            if (selected instanceof Reagent r) {
                reagentService.remove(r.getId());
                statusLabel.setText("Реактив #" + r.getId() + " удалён.");
            } else if (selected instanceof ReagentBatch b) {
                batchService.remove(b.getId());
                statusLabel.setText("Партия #" + b.getId() + " удалена.");
            } else if (selected instanceof StockMove m) {
                moveService.remove(m.getId());
                statusLabel.setText("Движение #" + m.getId() + " удалено.");
            }
        } catch (RuntimeException e) {
            UiAlerts.error("Ошибка: " + safeMessage(e));
        }
    }

    private void onLogout() {
        userService.logout();
        Platform.exit();
    }

    // ---------- Экспорт в XML ----------

    private void onSave() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Сохранить данные в XML-файл");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("XML-файлы", "*.xml"));
        chooser.setInitialFileName("data.xml");
        File file = chooser.showSaveDialog(stage);
        if (file == null) {
            return;
        }
        Path path = file.toPath();

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                labService.saveToFile(path);
                return null;
            }
        };
        setBusy(true, "Сохранение...");
        task.setOnSucceeded(e -> setBusy(false, "Данные сохранены в файл: " + path));
        task.setOnFailed(e -> {
            setBusy(false, "Сохранение не удалось.");
            UiAlerts.error("Ошибка: " + safeMessage(task.getException()));
        });
        new Thread(task).start();
    }

    /** Блокирует кнопки на время фоновой операции. */
    private void setBusy(boolean busy, String status) {
        saveButton.setDisable(busy);
        addButton.setDisable(busy);
        entityBox.setDisable(busy);
        if (busy) {
            editButton.setDisable(true);
            archiveButton.setDisable(true);
            deleteButton.setDisable(true);
        } else {
            updateButtons();
        }
        statusLabel.setText(status);
    }

    private String safeMessage(Throwable error) {
        if (error != null && error.getMessage() != null) {
            return error.getMessage();
        }
        return "неизвестная ошибка";
    }

    // ---------- Форматирование ----------

    private String formatRow(Object item) {
        if (item instanceof Reagent reagent) {
            String formula = reagent.getFormula() != null ? " (" + reagent.getFormula() + ")" : "";
            return "#" + reagent.getId() + " " + reagent.getName() + formula
                    + "    [owner: " + reagent.getOwnerUsername() + "]";
        }
        if (item instanceof ReagentBatch batch) {
            return "#" + batch.getId() + " " + batch.getLabel()
                    + " | " + InputParser.formatQuantity(batch.getQuantityCurrent())
                    + " " + batch.getUnit().name().toLowerCase()
                    + " | " + batch.getLocation()
                    + " | " + batch.getStatus().name()
                    + " | [owner: " + batch.getOwnerUsername() + "]";
        }
        if (item instanceof StockMove move) {
            String reason = (move.getReason() != null && !move.getReason().isEmpty())
                    ? move.getReason() : "-";
            return "#" + move.getId() + " " + move.getType().name()
                    + " " + InputParser.formatQuantity(move.getQuantity())
                    + " " + move.getUnit().name().toLowerCase()
                    + " | " + InputParser.formatDate(move.getMovedAt())
                    + " | " + reason
                    + " | [owner: " + move.getOwnerUsername() + "]";
        }
        return String.valueOf(item);
    }

    private String formatDetail(Object item) {
        if (item instanceof Reagent reagent) {
            return "Реактив #" + reagent.getId() + "\n"
                    + "Название: " + reagent.getName() + "\n"
                    + "Формула: " + orDash(reagent.getFormula()) + "\n"
                    + "CAS: " + orDash(reagent.getCas()) + "\n"
                    + "Класс опасности: " + orDash(reagent.getHazardClass()) + "\n"
                    + "Владелец: " + reagent.getOwnerUsername() + "\n"
                    + "Создан: " + reagent.getCreatedAt() + "\n"
                    + "Изменён: " + reagent.getUpdatedAt();
        }
        if (item instanceof ReagentBatch batch) {
            String reagentName;
            try {
                reagentName = reagentService.getById(batch.getReagentId()).getName();
            } catch (IllegalArgumentException e) {
                reagentName = "(реактив не найден)";
            }
            String expires = batch.getExpiresAt() != null
                    ? InputParser.formatDate(batch.getExpiresAt()) : "не указан";
            return "Партия #" + batch.getId() + "\n"
                    + "Реактив: #" + batch.getReagentId() + " " + reagentName + "\n"
                    + "Метка: " + batch.getLabel() + "\n"
                    + "Количество: " + InputParser.formatQuantity(batch.getQuantityCurrent())
                    + " " + batch.getUnit().name().toLowerCase() + "\n"
                    + "Место хранения: " + batch.getLocation() + "\n"
                    + "Срок годности: " + expires + "\n"
                    + "Статус: " + batch.getStatus().name() + "\n"
                    + "Владелец: " + batch.getOwnerUsername() + "\n"
                    + "Создана: " + batch.getCreatedAt() + "\n"
                    + "Изменена: " + batch.getUpdatedAt();
        }
        if (item instanceof StockMove move) {
            return "Движение #" + move.getId() + "\n"
                    + "Партия: #" + move.getBatchId() + "\n"
                    + "Тип: " + move.getType().name() + "\n"
                    + "Количество: " + InputParser.formatQuantity(move.getQuantity())
                    + " " + move.getUnit().name().toLowerCase() + "\n"
                    + "Причина: " + orDash(move.getReason()) + "\n"
                    + "Владелец: " + move.getOwnerUsername() + "\n"
                    + "Время операции: " + move.getMovedAt() + "\n"
                    + "Создано: " + move.getCreatedAt();
        }
        return String.valueOf(item);
    }

    private String orDash(String value) {
        return (value == null || value.isEmpty()) ? "—" : value;
    }
}
