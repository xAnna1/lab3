package ru.javalaboratory1.lab.cli;

import ru.javalaboratory1.lab.cli.commands.AuthCommands;
import ru.javalaboratory1.lab.cli.commands.BatchCommands;
import ru.javalaboratory1.lab.cli.commands.MoveCommands;
import ru.javalaboratory1.lab.cli.commands.ReagentCommands;
import ru.javalaboratory1.lab.cli.commands.ReportCommands;
import ru.javalaboratory1.lab.cli.commands.StorageCommands;
import ru.javalaboratory1.lab.service.LabService;
import ru.javalaboratory1.lab.service.ReagentBatchService;
import ru.javalaboratory1.lab.service.ReagentService;
import ru.javalaboratory1.lab.service.StockMoveService;
import ru.javalaboratory1.lab.service.UserService;
import ru.javalaboratory1.lab.storage.FileLoadException;

public class CommandRunner {

    private final ConsoleIO io;
    private final UserService userService;
    private final ReagentCommands reagentCommands;
    private final BatchCommands batchCommands;
    private final MoveCommands moveCommands;
    private final ReportCommands reportCommands;
    private final StorageCommands storageCommands;
    private final AuthCommands authCommands;

    public CommandRunner(ConsoleIO io, UserService userService,
                         ReagentService reagentService, ReagentBatchService batchService,
                         StockMoveService moveService, LabService labService) {
        this.io = io;
        this.userService = userService;
        this.reagentCommands = new ReagentCommands(io, reagentService);
        this.batchCommands = new BatchCommands(io, reagentService, batchService);
        this.moveCommands = new MoveCommands(io, moveService);
        this.reportCommands = new ReportCommands(io, reagentService, batchService);
        this.storageCommands = new StorageCommands(io, labService);
        this.authCommands = new AuthCommands(io, userService);
    }

    public void run() {
        io.println("Система учёта реактивов. Введите 'help' для справки.");
        while (true) {
            String line = io.readLine("> ");
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\s+");
            String command = parts[0];
            try {
                switch (command) {
                    // Чтение и справка — доступны всем (зафиксированный выбор).
                    case "reag_list"     -> reagentCommands.runReagList(parts);
                    case "batch_list"    -> batchCommands.runBatchList(parts);
                    case "batch_show"    -> batchCommands.runBatchShow(parts);
                    case "move_list"     -> moveCommands.runMoveList(parts);
                    case "stock_report"  -> reportCommands.runStockReport(parts);
                    case "help"          -> printHelp();
                    case "whoami"        -> authCommands.runWhoami();

                    // Команды управления сессией — не требуют входа.
                    case "register"      -> authCommands.runRegister();
                    case "login"         -> authCommands.runLogin();
                    case "logout"        -> authCommands.runLogout();

                    // Изменение данных — только для авторизованных.
                    case "reag_add"      -> { requireAuth(); reagentCommands.runReagAdd(); }
                    case "batch_add"     -> { requireAuth(); batchCommands.runBatchAdd(parts); }
                    case "move_add"      -> { requireAuth(); moveCommands.runMoveAdd(parts); }
                    case "batch_update"  -> { requireAuth(); batchCommands.runBatchUpdate(parts); }
                    case "batch_archive" -> { requireAuth(); batchCommands.runBatchArchive(parts); }
                    case "save"          -> { requireAuth(); storageCommands.runSave(parts); }

                    case "exit" -> {
                        io.println("До свидания!");
                        return;
                    }
                    default -> io.println(
                            "Неизвестная команда: '" + command + "'. Введите 'help' для справки.");
                }
            } catch (FileLoadException e) {
                io.println(e.getMessage());
            } catch (IllegalArgumentException e) {
                io.println("Ошибка: " + e.getMessage());
            } catch (Exception e) {
                io.println("Ошибка: " + e.getMessage());
            }
        }
    }

    /** Бросает понятную ошибку, если пользователь не выполнил login. */
    private void requireAuth() {
        userService.requireAuthenticated();
    }

    private void printHelp() {
        io.println("Доступные команды:");
        io.println("  register                              — зарегистрировать пользователя");
        io.println("  login                                 — войти под пользователем");
        io.println("  logout                                — выйти");
        io.println("  whoami                                — показать текущего пользователя");
        io.println("  reag_add                              — создать реактив (требуется вход)");
        io.println("  reag_list [--q TEXT]                  — список реактивов");
        io.println("  batch_add <reagent_id>                — создать партию (требуется вход)");
        io.println("  batch_list <reagent_id> [--active]    — партии реактива");
        io.println("  batch_show <batch_id>                 — карточка партии");
        io.println("  move_add <batch_id>                   — добавить движение (требуется вход)");
        io.println("  move_list <batch_id> [--last N]       — история движений");
        io.println("  batch_update <batch_id> field=value   — обновить поля партии (требуется вход)");
        io.println("                                          поля: location, label, expiresAt, status");
        io.println("  batch_archive <batch_id>              — архивировать партию (требуется вход)");
        io.println("  stock_report [--expires-before DATE]  — отчёт о просрочке (DATE: YYYY-MM-DD)");
        io.println("  save <path>                           — XML-снимок (экспорт; требуется вход)");
        io.println("  help                                  — эта справка");
        io.println("  exit                                  — выход");
        io.println("");
        io.println("Изменять/архивировать можно только свои объекты.");
    }
}
