import javax.swing.*;
import javax.swing.text.DefaultCaret;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;

class KnowledgeBase {
    private final List<String> questions = new ArrayList<>();
    private final List<String> answers = new ArrayList<>();
    private final Path path;

    KnowledgeBase(String filename) {
        path = Paths.get(filename);
        if (Files.exists(path)) loadFromFile();
        else loadDefaults();
    }

    private void loadDefaults() {
        add("what is your name", "I am CodeAlpha Chatbot.");
        add("how are you", "I'm a program — I don't have feelings, but I'm ready to help!");
        add("what can you do", "I can answer FAQs, simulate simple AI replies, learn new Q&A, and run in a GUI.");
        add("how to learn java", "Practice regularly: start with basics, build projects, read docs and practice problems.");
        add("what is java", "Java is a high-level, class-based, object-oriented programming language.");
    }

    void loadFromFile() {
        try (BufferedReader br = Files.newBufferedReader(path)) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split("\\|", 2);
                if (parts.length == 2) add(parts[0].trim().toLowerCase(), parts[1].trim());
            }
        } catch (IOException ignored) {}
    }

    synchronized void add(String q, String a) {
        questions.add(q.toLowerCase());
        answers.add(a);
    }

    synchronized void persist() throws IOException {
        try (BufferedWriter bw = Files.newBufferedWriter(path)) {
            for (int i = 0; i < questions.size(); i++) {
                bw.write(questions.get(i).replace("|", " ") + " | " + answers.get(i).replace("|", " "));
                bw.newLine();
            }
        }
    }

    synchronized String findBestMatch(String userInput) {
        String input = sanitize(userInput);
        List<String> tokens = tokenize(input);
        if (tokens.isEmpty()) return null;
        double bestScore = 0.0;
        int bestIdx = -1;
        for (int i = 0; i < questions.size(); i++) {
            String q = questions.get(i);
            List<String> qtokens = tokenize(q);
            double score = overlapScore(tokens, qtokens);
            if (score > bestScore) {
                bestScore = score;
                bestIdx = i;
            }
        }
        if (bestScore >= 0.35 && bestIdx >= 0) return answers.get(bestIdx);
        return null;
    }

    private static String sanitize(String s) {
        return s == null ? "" : s.toLowerCase().replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
    }

    private static List<String> tokenize(String s) {
        if (s == null || s.isEmpty()) return new ArrayList<>();
        return Arrays.asList(s.split(" "));
    }

    private static double overlapScore(List<String> a, List<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        Set<String> sa = new HashSet<>(a);
        Set<String> sb = new HashSet<>(b);
        int inter = 0;
        for (String t : sa) if (sb.contains(t)) inter++;
        int union = sa.size() + sb.size() - inter;
        return union == 0 ? 0.0 : (double) inter / union;
    }

    synchronized String learn(String q, String a) {
        String sq = q.toLowerCase().trim();
        for (int i = 0; i < questions.size(); i++) {
            if (questions.get(i).equals(sq)) {
                answers.set(i, a);
                return "Updated existing answer.";
            }
        }
        add(sq, a);
        try { persist(); } catch (IOException ignored) {}
        return "Learned new Q&A.";
    }

    synchronized List<String> listFAQ() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            out.add((i+1) + ". Q: " + questions.get(i) + "  =>  A: " + answers.get(i));
        }
        return out;
    }
}

class Chatbot {
    private final KnowledgeBase kb;
    private final Random rnd = new Random();

    Chatbot(KnowledgeBase kb) { this.kb = kb; }

    String reply(String input) {
        if (input == null) return "I didn't catch that.";
        String trimmed = input.trim();
        if (trimmed.isEmpty()) return "Please type something.";
        String lower = trimmed.toLowerCase();

        if (lower.equals("help")) return "Commands: help | faq | learn | exit | gui (if supported). Type questions normally.";
        if (lower.equals("faq")) {
            List<String> list = kb.listFAQ();
            return String.join("\n", list);
        }
        if (lower.startsWith("learn ")) {
            String payload = trimmed.substring(6).trim();
            String[] parts = payload.split("\\|", 2);
            if (parts.length < 2) return "Learning format: learn question | answer";
            return kb.learn(parts[0].trim(), parts[1].trim());
        }

        String kbAnswer = kb.findBestMatch(trimmed);
        if (kbAnswer != null) return kbAnswer;

        String rule = ruleBased(trimmed);
        if (rule != null) return rule;

        return fallbackResponse(trimmed);
    }

    private String ruleBased(String input) {
        String l = input.toLowerCase();
        if (l.contains("your name")) return "I am CodeAlpha Chatbot.";
        if (l.matches(".*\\b(hi|hello|hey)\\b.*")) return pick("Hello!", "Hi there!", "Hey! How can I help?");
        if (l.contains("time")) return "I can't access real-time clock in this demo.";
        if (l.contains("java")) return "Java is a versatile programming language — practice building projects!";
        return null;
    }

    private String pick(String... opts) { return opts[rnd.nextInt(opts.length)]; }

    private String fallbackResponse(String input) {
        return "I don't have a confident answer. You can teach me using:\nlearn your question | the answer\nor type 'help' for commands.";
    }
}

public class ChatbotApp {
    public static void main(String[] args) {
        KnowledgeBase kb = new KnowledgeBase("faqs.txt");
        Chatbot bot = new Chatbot(kb);
        if (args.length > 0 && args[0].equalsIgnoreCase("gui")) {
            SwingUtilities.invokeLater(() -> new ChatbotGUI(bot));
        } else {
            runConsole(bot);
        }
    }

    private static void runConsole(Chatbot bot) {
        Scanner sc = new Scanner(System.in);
        System.out.println("CodeAlpha Chatbot (type 'help' for commands, 'exit' to quit)");
        while (true) {
            System.out.print("> ");
            String in;
            try { in = sc.nextLine(); } catch (NoSuchElementException e) { break; }
            if (in == null) break;
            if (in.equalsIgnoreCase("exit")) { System.out.println("Goodbye."); break; }
            String out = bot.reply(in);
            System.out.println(out);
        }
        sc.close();
    }
}

class ChatbotGUI extends JFrame {
    private final Chatbot bot;
    private final JTextArea display;
    private final JTextField input;

    ChatbotGUI(Chatbot bot) {
        super("CodeAlpha Chatbot");
        this.bot = bot;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(600, 450);
        setLayout(new BorderLayout());

        display = new JTextArea();
        display.setEditable(false);
        display.setLineWrap(true);
        display.setWrapStyleWord(true);
        JScrollPane scroll = new JScrollPane(display);
        add(scroll, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        input = new JTextField();
        bottom.add(input, BorderLayout.CENTER);
        JButton send = new JButton("Send");
        bottom.add(send, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        DefaultCaret caret = (DefaultCaret)display.getCaret();
        caret.setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);

        append("CodeAlpha Chatbot GUI (type 'help' for commands)\n");

        ActionListener sendAction = e -> {
            String text = input.getText().trim();
            if (text.isEmpty()) return;
            append("You: " + text + "\n");
            if (text.equalsIgnoreCase("exit")) { append("Bot: Goodbye.\n"); System.exit(0); }
            String response = bot.reply(text);
            append("Bot: " + response + "\n\n");
            input.setText("");
        };

        send.addActionListener(sendAction);
        input.addActionListener(sendAction);

        setVisible(true);
    }

    private void append(String s) { display.append(s); }
}
