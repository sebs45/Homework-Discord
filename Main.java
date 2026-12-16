import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Scanner;
import java.util.Stack;

class Homework {
    private int amount;
    private String subject;
    private String dueDate;

    public Homework(int amount, String subject, String dueDate) {
        this.amount = amount;
        this.subject = subject;
        this.dueDate = dueDate;
    }

    public int getAmount() { return amount; }
    public String getSubject() { return subject; }
    public String getDueDate() { return dueDate; }

    public void setDueDate(String newDue) {
        this.dueDate = newDue.isEmpty() ? "None" : newDue;
    }

    public void addAmount(int extra) {
        if (extra > 0) {
            this.amount += extra;
        }
    }

    public void completeAmount(int count) {
        if (amount > 0 && count > 0) {
            int actual = Math.min(count, amount);
            String oldDue = this.dueDate;
            amount -= actual;
            if (amount == 0) {
                this.dueDate = "None";
                System.out.println("🎉 BOOM! Checked off " + actual + " " + subject + " assignment(s) (Due: " + oldDue + "). " + subject + " is 100% DONE! ✨");
            } else {
                System.out.println("🔥 Nice! Checked off " + actual + " " + subject + " assignment(s) (Due: " + oldDue + ")! (" + amount + " left)");
            }
        } else {
            System.out.println("✨ " + subject + " is already completely done!");
        }
    }

    public String toCsvLine() {
        return subject + "," + amount + "," + dueDate;
    }

    public String formatLine() {
        if (amount == 0) {
            return "  ✅ [DONE!] " + subject + " — All caught up! 🌟";
        }
        String dueBadge = dueDate.equalsIgnoreCase("None") ? "🌿 No due date" : "⏰ Due: " + dueDate;
        return "  📌 [ ] " + subject + " -> " + amount + " left  (" + dueBadge + ")";
    }

    public String formatFunResultLine() {
        if (amount == 0) {
            return "  🏆 [COMPLETED] " + subject + " — 100% Crushed!";
        }
        String dueBadge = dueDate.equalsIgnoreCase("None") ? "No due date" : "Due: " + dueDate;
        return "  🎯 [IN PROGRESS] " + subject + " — " + amount + " left (" + dueBadge + ")";
    }
}

class CheckOffAction {
    private String subject;
    private String previousDueDate;
    private int count;

    public CheckOffAction(String subject, String previousDueDate, int count) {
        this.subject = subject;
        this.previousDueDate = previousDueDate;
        this.count = count;
    }

    public String getSubject() { return subject; }
    public String getPreviousDueDate() { return previousDueDate; }
    public int getCount() { return count; }
}

public class Main {
    private static final String SAVE_FILE = "homework_data.csv";
    private static final String RESULTS_FILE = "homework_results.txt";
    private static final String DISCORD_WEBHOOK_ENV = "DISCORD_WEBHOOK_URL";
    private static final int DISCORD_MESSAGE_LIMIT = 1900;
    private static final ZoneId USER_TIMEZONE = ZoneId.of("America/Indiana/Indianapolis");
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public static void saveProgress(List<Homework> list) {
        try (PrintWriter writer = new PrintWriter(new FileWriter(SAVE_FILE))) {
            for (Homework h : list) {
                writer.println(h.toCsvLine());
            }
        } catch (IOException e) {
            System.out.println("⚠️ Error saving progress: " + e.getMessage());
        }
    }

    public static void saveResultForLater(List<Homework> list, String note) {
        String report = formatHomeworkReport(list, note);
        try (PrintWriter writer = new PrintWriter(new FileWriter(RESULTS_FILE, true))) {
            writer.print(report);
            writer.println();
        } catch (IOException e) {
            System.out.println("⚠️ Error saving results: " + e.getMessage());
            return;
        }
        sendDiscordReport(report);
    }

    private static String formatHomeworkReport(List<Homework> list, String note) {
        String timestamp = LocalDateTime.now(USER_TIMEZONE).format(DateTimeFormatter.ofPattern("yyyy-MM-dd hh:mm a"));
        StringBuilder report = new StringBuilder();
        report.append("╔══════════════════════════════════════════════════════════╗\n");
        report.append("  📚 HOMEWORK REPORT: ").append(note.toUpperCase()).append('\n');
        report.append("  🕒 Saved on: ").append(timestamp).append('\n');
        report.append("╠══════════════════════════════════════════════════════════╣\n");
        int total = 0;
        int completedSubjects = 0;
        for (Homework h : list) {
            report.append(h.formatFunResultLine()).append('\n');
            total += h.getAmount();
            if (h.getAmount() == 0) completedSubjects++;
        }
        report.append("╠══════════════════════════════════════════════════════════╣\n");
        report.append("  📊 Subjects Finished: ").append(completedSubjects).append(" / ").append(list.size()).append('\n');
        if (total == 0) {
            report.append("  🎉 STATUS: ALL HOMEWORK 100% COMPLETE! TIME TO RELAX! 🎮🍕\n");
        } else {
            report.append("  🚀 Total Assignments Remaining: ").append(total).append(" — Keep going!\n");
        }
        report.append("╚══════════════════════════════════════════════════════════╝\n");
        return report.toString();
    }

    private static void sendDiscordReport(String report) {
        String webhookUrl = System.getenv(DISCORD_WEBHOOK_ENV);
        if (webhookUrl == null || webhookUrl.isBlank()) return;

        URI webhookUri;
        try {
            webhookUri = URI.create(webhookUrl.trim());
        } catch (IllegalArgumentException e) {
            System.out.println("⚠️ Discord report not sent: DISCORD_WEBHOOK_URL is not a valid URL.");
            return;
        }
        String host = webhookUri.getHost();
        int port = webhookUri.getPort();
        if (!"https".equalsIgnoreCase(webhookUri.getScheme())
                || host == null
                || !(host.equalsIgnoreCase("discord.com") || host.equalsIgnoreCase("discordapp.com"))
                || webhookUri.getUserInfo() != null
                || (port != -1 && port != 443)
                || webhookUri.getRawFragment() != null
                || !webhookUri.getPath().startsWith("/api/webhooks/")) {
            System.out.println("⚠️ Discord report not sent: DISCORD_WEBHOOK_URL must be a Discord webhook URL.");
            return;
        }

        for (String message : splitDiscordMessages(report)) {
            try {
                HttpRequest request = HttpRequest.newBuilder(webhookUri)
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(toDiscordPayload(message), StandardCharsets.UTF_8))
                        .build();
                HttpResponse<Void> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.discarding());
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    System.out.println("⚠️ Discord did not accept the report (HTTP " + response.statusCode() + ").");
                    return;
                }
            } catch (IOException e) {
                System.out.println("⚠️ Could not send the report to Discord. It was saved locally.");
                return;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("⚠️ Sending the report to Discord was interrupted. It was saved locally.");
                return;
            }
        }
        System.out.println("📨 Homework report sent to Discord.");
    }

    private static List<String> splitDiscordMessages(String report) {
        List<String> messages = new ArrayList<>();
        int start = 0;
        while (start < report.length()) {
            int end = Math.min(start + DISCORD_MESSAGE_LIMIT, report.length());
            if (end < report.length()) {
                int newline = report.lastIndexOf('\n', end - 1);
                if (newline > start) {
                    end = newline + 1;
                } else if (Character.isHighSurrogate(report.charAt(end - 1))) {
                    end--;
                }
            }
            messages.add(report.substring(start, end));
            start = end;
        }
        return messages;
    }

    private static String toDiscordPayload(String message) {
        StringBuilder payload = new StringBuilder("{\"content\":\"");
        for (int i = 0; i < message.length(); i++) {
            char character = message.charAt(i);
            switch (character) {
                case '"':
                    payload.append("\\\"");
                    break;
                case '\\':
                    payload.append("\\\\");
                    break;
                case '\b':
                    payload.append("\\b");
                    break;
                case '\f':
                    payload.append("\\f");
                    break;
                case '\n':
                    payload.append("\\n");
                    break;
                case '\r':
                    payload.append("\\r");
                    break;
                case '\t':
                    payload.append("\\t");
                    break;
                default:
                    if (character < 0x20) {
                        payload.append(String.format("\\u%04x", (int) character));
                    } else {
                        payload.append(character);
                    }
            }
        }
        return payload.append("\",\"allowed_mentions\":{\"parse\":[]}}").toString();
    }

    public static void printFunBanner(List<Homework> list, int totalRemaining) {
        int completedSubjects = 0;
        for (Homework h : list) {
            if (h.getAmount() == 0) completedSubjects++;
        }

        int barLength = 20;
        int filled = list.isEmpty() ? barLength : (int) Math.round(((double) completedSubjects / list.size()) * barLength);
        StringBuilder bar = new StringBuilder("[");
        for (int i = 0; i < barLength; i++) {
            bar.append(i < filled ? "█" : "░");
        }
        bar.append("]");

        System.out.println("\n╔══════════════════════════════════════════════════════════╗");
        System.out.println("║              🎒✨ MY HOMEWORK QUEST ✨🎒                 ║");
        System.out.println("╠══════════════════════════════════════════════════════════╣");
        for (Homework h : list) {
            System.out.println(h.formatLine());
        }
        System.out.println("╠══════════════════════════════════════════════════════════╣");
        System.out.println("  📈 Subject Progress: " + bar + " (" + completedSubjects + "/" + list.size() + " done)");
        System.out.println("  📝 Total Remaining:  " + totalRemaining + " assignment(s)");
        System.out.println("╚══════════════════════════════════════════════════════════╝");
    }

    public static void printVictoryScreen(List<Homework> list) {
        System.out.println("\n✨🎊🏆🎉✨🎊🏆🎉✨🎊🏆🎉✨🎊🏆🎉✨🎊🏆🎉✨");
        System.out.println("      🌟 VICTORY! ALL HOMEWORK IS DONE! 🌟");
        System.out.println("✨🎊🏆🎉✨🎊🏆🎉✨🎊🏆🎉✨🎊🏆🎉✨🎊🏆🎉✨");
        System.out.println("  You crushed every single assignment today:");
        for (Homework h : list) {
            System.out.println("   🏅 " + h.getSubject() + " — 100% Complete!");
        }
        System.out.println("--------------------------------------------------");
    }

    public static List<Homework> loadProgress() {
        File file = new File(SAVE_FILE);
        if (!file.exists()) return null;

        List<Homework> list = new ArrayList<>();
        try (Scanner fileScanner = new Scanner(file)) {
            while (fileScanner.hasNextLine()) {
                String[] parts = fileScanner.nextLine().split(",");
                if (parts.length == 3) {
                    list.add(new Homework(Integer.parseInt(parts[1]), parts[0], parts[2]));
                }
            }
            return list.isEmpty() ? null : list;
        } catch (Exception e) {
            return null;
        }
    }

    public static int getValidAmount(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            if (scanner.hasNextInt()) {
                int num = scanner.nextInt();
                scanner.nextLine();
                if (num >= 0) return num;
                System.out.println("⚠️ Please enter 0 or a positive number.");
            } else {
                System.out.println("⚠️ Invalid input. Please enter a whole number.");
                scanner.nextLine();
            }
        }
    }

    public static List<Homework> createHomeworkEntries(Scanner scanner, String subject, int amount) {
        List<Homework> entries = new ArrayList<>();
        if (amount == 0) {
            entries.add(new Homework(0, subject, "None"));
            return entries;
        }

        if (amount > 1) {
            System.out.print("📅 Do these " + amount + " " + subject + " assignments have different due dates? (yes/no): ");
            String diff = scanner.nextLine().trim();
            if (diff.equalsIgnoreCase("yes") || diff.equalsIgnoreCase("y")) {
                for (int i = 1; i <= amount; i++) {
                    System.out.print("  ⏰ Due date for " + subject + " #" + i + " (e.g., 12/15, or press Enter for none): ");
                    String due = scanner.nextLine().trim().replace(",", ";");
                    String finalDue = due.isEmpty() ? "None" : due;

                    Homework existing = findExactEntry(entries, subject, finalDue);
                    if (existing != null) {
                        existing.addAmount(1);
                    } else {
                        entries.add(new Homework(1, subject, finalDue));
                    }
                }
                return entries;
            }
        }

        System.out.print("⏰ " + subject + " due date (e.g., 12/15, or press Enter for none): ");
        String dueDate = scanner.nextLine().trim().replace(",", ";");
        entries.add(new Homework(amount, subject, dueDate.isEmpty() ? "None" : dueDate));
        return entries;
    }

    public static List<Homework> findAllBySubject(List<Homework> list, String name) {
        List<Homework> matches = new ArrayList<>();
        for (Homework h : list) {
            if (h.getSubject().equalsIgnoreCase(name)) {
                matches.add(h);
            }
        }
        return matches;
    }

    public static Homework findExactEntry(List<Homework> list, String subject, String dueDate) {
        for (Homework h : list) {
            if (h.getSubject().equalsIgnoreCase(subject) && h.getDueDate().equalsIgnoreCase(dueDate)) {
                return h;
            }
        }
        return null;
    }

    public static Homework selectEntry(Scanner scanner, List<Homework> matches, String actionDescription) {
        if (matches.isEmpty()) return null;
        if (matches.size() == 1) return matches.get(0);

        System.out.println("🔎 Multiple due dates found for " + matches.get(0).getSubject() + ". Choose which one to " + actionDescription + ":");
        for (int i = 0; i < matches.size(); i++) {
            System.out.println("  " + (i + 1) + ") " + matches.get(i).formatLine());
        }

        while (true) {
            int choice = getValidAmount(scanner, "👉 Enter number (1-" + matches.size() + "): ");
            if (choice >= 1 && choice <= matches.size()) {
                return matches.get(choice - 1);
            }
            System.out.println("⚠️ Invalid selection. Please pick a number between 1 and " + matches.size() + ".");
        }
    }

    public static void mergeDuplicateEntries(List<Homework> list) {
        for (int i = 0; i < list.size(); i++) {
            for (int j = i + 1; j < list.size(); j++) {
                Homework first = list.get(i);
                Homework second = list.get(j);
                if (first.getSubject().equalsIgnoreCase(second.getSubject()) &&
                    first.getDueDate().equalsIgnoreCase(second.getDueDate())) {
                    first.addAmount(second.getAmount());
                    list.remove(j);
                    j--;
                }
            }
        }
    }

    public static void editDueDateFlow(Scanner scanner, List<Homework> homeworkList) {
        System.out.print("📅 Which subject's due date do you want to edit? ");
        String subChoice = scanner.nextLine().trim();
        List<Homework> matches = findAllBySubject(homeworkList, subChoice);

        if (!matches.isEmpty()) {
            Homework target = selectEntry(scanner, matches, "change the due date for");
            System.out.print("⏰ Enter new due date for " + target.getSubject() + " (currently '" + target.getDueDate() + "', or press Enter for 'None'): ");
            String newDue = scanner.nextLine().trim().replace(",", ";");
            target.setDueDate(newDue);
            mergeDuplicateEntries(homeworkList);
            saveProgress(homeworkList);
            System.out.println("✅ Updated " + target.getSubject() + " due date to: " + target.getDueDate());
        } else {
            System.out.println("❌ Subject not found.");
        }
    }

    public static boolean checkOffSubject(Scanner scanner, List<Homework> homeworkList, Stack<CheckOffAction> undoHistory, String subjectName) {
        List<Homework> matches = findAllBySubject(homeworkList, subjectName);
        if (matches.isEmpty()) {
            return false;
        }

        List<Homework> activeMatches = new ArrayList<>();
        for (Homework h : matches) {
            if (h.getAmount() > 0) activeMatches.add(h);
        }

        if (activeMatches.isEmpty()) {
            matches.get(0).completeAmount(1);
        } else {
            Homework target = selectEntry(scanner, activeMatches, "check off");
            int available = target.getAmount();
            int countToComplete = 1;

            if (available > 1) {
                while (true) {
                    countToComplete = getValidAmount(scanner, "⚡ How many " + target.getSubject() + " assignments (Due: " + target.getDueDate() + ") to check off? (1-" + available + "): ");
                    if (countToComplete >= 1 && countToComplete <= available) {
                        break;
                    }
                    System.out.println("⚠️ Please enter a number between 1 and " + available + ".");
                }
            }

            String savedDue = target.getDueDate();
            target.completeAmount(countToComplete);
            undoHistory.push(new CheckOffAction(target.getSubject(), savedDue, countToComplete));
            if (target.getAmount() == 0 && matches.size() > 1) {
                homeworkList.remove(target);
            }
            saveProgress(homeworkList);
        }
        return true;
    }

    public static void batchCheckOffFlow(Scanner scanner, List<Homework> homeworkList, Stack<CheckOffAction> undoHistory) {
        System.out.println("\n⚡ --- Rapid Batch Check-Off Mode --- ⚡");
        while (true) {
            int remaining = 0;
            System.out.println("\n📋 Current Remaining:");
            for (Homework h : homeworkList) {
                if (h.getAmount() > 0) {
                    System.out.println(h.formatLine());
                    remaining += h.getAmount();
                }
            }
            if (remaining == 0) {
                System.out.println("🎉 Everything is checked off!");
                break;
            }
            System.out.print("👉 Enter subject to check off (or type 'back' to return): ");
            String sub = scanner.nextLine().trim();
            if (sub.equalsIgnoreCase("back") || sub.isEmpty()) {
                break;
            }
            if (!checkOffSubject(scanner, homeworkList, undoHistory, sub)) {
                System.out.println("❌ Subject not found. Try again or type 'back'.");
            }
        }
    }

    public static void undoLastCheckOff(List<Homework> homeworkList, Stack<CheckOffAction> undoHistory) {
        if (undoHistory.isEmpty()) {
            System.out.println("🤷 Nothing to undo!");
            return;
        }

        CheckOffAction last = undoHistory.pop();
        List<Homework> matches = findAllBySubject(homeworkList, last.getSubject());
        Homework exactMatch = findExactEntry(homeworkList, last.getSubject(), last.getPreviousDueDate());

        if (exactMatch != null) {
            exactMatch.addAmount(last.getCount());
        } else if (matches.size() == 1 && matches.get(0).getAmount() == 0) {
            Homework entry = matches.get(0);
            entry.addAmount(last.getCount());
            entry.setDueDate(last.getPreviousDueDate());
        } else {
            homeworkList.add(new Homework(last.getCount(), last.getSubject(), last.getPreviousDueDate()));
        }

        mergeDuplicateEntries(homeworkList);
        saveProgress(homeworkList);
        System.out.println("⏪ Undid check-off: Restored " + last.getCount() + " " + last.getSubject() + " assignment(s) (Due: " + last.getPreviousDueDate() + ")!");
    }

    public static void sortByDueDate(List<Homework> list) {
        list.sort(Comparator
            .comparing((Homework h) -> h.getAmount() == 0)
            .thenComparing(h -> h.getDueDate().equalsIgnoreCase("None"))
            .thenComparing(Homework::getDueDate, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Homework::getSubject, String.CASE_INSENSITIVE_ORDER)
        );
    }

    public static List<Homework> setupInitialSubjects(Scanner scanner) {
        List<Homework> list = new ArrayList<>();
        System.out.print("📚 Enter your subjects separated by commas (or press Enter for Math, Bio, SS, ELA): ");
        String input = scanner.nextLine().trim();

        if (input.isEmpty()) {
            String[] defaults = {"Math", "Bio", "SS", "ELA"};
            for (String sub : defaults) {
                int amount = getValidAmount(scanner, "📝 " + sub + " amount: ");
                list.addAll(createHomeworkEntries(scanner, sub, amount));
            }
        } else {
            String[] customSubjects = input.split(",");
            for (String raw : customSubjects) {
                String cleanSub = raw.trim().replace(",", ";");
                if (!cleanSub.isEmpty() && findAllBySubject(list, cleanSub).isEmpty()) {
                    int amount = getValidAmount(scanner, "📝 " + cleanSub + " amount: ");
                    list.addAll(createHomeworkEntries(scanner, cleanSub, amount));
                }
            }
            if (list.isEmpty()) {
                System.out.println("⚠️ No valid subjects entered. Loading defaults...");
                for (String sub : new String[]{"Math", "Bio", "SS", "ELA"}) {
                    int amount = getValidAmount(scanner, "📝 " + sub + " amount: ");
                    list.addAll(createHomeworkEntries(scanner, sub, amount));
                }
            }
        }
        return list;
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        List<Homework> homeworkList = loadProgress();
        Stack<CheckOffAction> undoHistory = new Stack<>();

        if (homeworkList != null) {
            System.out.println("📂 Loaded saved progress from " + SAVE_FILE + "!");
        } else {
            System.out.println("🚀 Welcome to Homework Quest! Let's set up your assignments:");
            homeworkList = setupInitialSubjects(scanner);
            saveProgress(homeworkList);
            saveResultForLater(homeworkList, "Initial Homework List");
        }

        while (true) {
            int totalRemaining = 0;
            for (Homework h : homeworkList) {
                totalRemaining += h.getAmount();
            }

            printFunBanner(homeworkList, totalRemaining);

            if (totalRemaining == 0) {
                printVictoryScreen(homeworkList);
                saveResultForLater(homeworkList, "Completed Homework");

                while (true) {
                    System.out.print("🎮 Summary options: 'due' (edit due date) | 'undo' | 'keep' (back to list) | 'done' (exit): ");
                    String summaryChoice = scanner.nextLine().trim();

                    if (summaryChoice.equalsIgnoreCase("due")) {
                        editDueDateFlow(scanner, homeworkList);
                    } else if (summaryChoice.equalsIgnoreCase("undo")) {
                        undoLastCheckOff(homeworkList, undoHistory);
                        break;
                    } else if (summaryChoice.equalsIgnoreCase("keep")) {
                        saveProgress(homeworkList);
                        break;
                    } else if (summaryChoice.equalsIgnoreCase("done")) {
                        new File(SAVE_FILE).delete();
                        System.out.println("🎊 Session finished and save file cleared! Great work today!");
                        scanner.close();
                        return;
                    } else {
                        System.out.println("⚠️ Invalid option. Please type 'due', 'undo', 'keep', or 'done'.");
                    }
                }
                continue;
            }

            System.out.print("\n🎮 Commands: [Subject] check off | 'check' (batch) | 'undo' | 'add' | 'due' | 'sort' | 'save' | 'reset' | 'quit'\n> ");
            String choice = scanner.nextLine().trim();

            if (choice.equalsIgnoreCase("quit")) {
                saveResultForLater(homeworkList, "Session Progress");
                System.out.println("💾 Saved! You can close the tab and resume your quest anytime.");
                break;
            } else if (choice.equalsIgnoreCase("save")) {
                saveResultForLater(homeworkList, "Saved Snapshot");
                System.out.println("📸 Snapshot saved to " + RESULTS_FILE + "!");
            } else if (choice.equalsIgnoreCase("reset")) {
                File saveFile = new File(SAVE_FILE);
                if (saveFile.exists() && !saveFile.delete()) {
                    System.out.println("⚠️ Warning: Could not delete " + SAVE_FILE + ".");
                } else {
                    System.out.println("🧹 Active progress cleared! Click Run again to start a fresh quest.");
                }
                break;
            } else if (choice.equalsIgnoreCase("sort")) {
                sortByDueDate(homeworkList);
                saveProgress(homeworkList);
                System.out.println("🗂️ Checklist sorted by due date!");
            } else if (choice.equalsIgnoreCase("due")) {
                editDueDateFlow(scanner, homeworkList);
            } else if (choice.equalsIgnoreCase("undo")) {
                undoLastCheckOff(homeworkList, undoHistory);
            } else if (choice.equalsIgnoreCase("check")) {
                batchCheckOffFlow(scanner, homeworkList, undoHistory);
            } else if (choice.equalsIgnoreCase("add")) {
                System.out.print("➕ Enter existing subject or a new subject name: ");
                String subChoice = scanner.nextLine().trim().replace(",", ";");
                if (subChoice.isEmpty()) {
                    System.out.println("⚠️ Subject name cannot be empty.");
                    continue;
                }

                List<Homework> existingMatches = findAllBySubject(homeworkList, subChoice);
                String properSubjectName = !existingMatches.isEmpty() ? existingMatches.get(0).getSubject() : subChoice;

                int extra = getValidAmount(scanner, "📝 How many assignments to add to " + properSubjectName + "? ");
                if (extra > 0) {
                    if (existingMatches.size() == 1 && existingMatches.get(0).getAmount() == 0) {
                        homeworkList.remove(existingMatches.get(0));
                    }
                    List<Homework> newEntries = createHomeworkEntries(scanner, properSubjectName, extra);
                    homeworkList.addAll(newEntries);
                    mergeDuplicateEntries(homeworkList);
                    saveProgress(homeworkList);
                    System.out.println("✨ Added " + extra + " to " + properSubjectName + "!");
                } else if (existingMatches.isEmpty()) {
                    homeworkList.add(new Homework(0, properSubjectName, "None"));
                    saveProgress(homeworkList);
                    System.out.println("✨ Added subject " + properSubjectName + " with 0 assignments.");
                }
            } else {
                if (!checkOffSubject(scanner, homeworkList, undoHistory, choice)) {
                    System.out.println("❓ Unknown command or subject. Type a listed subject or 'add' to create it.");
                }
            }
        }
        scanner.close();
    }
}
