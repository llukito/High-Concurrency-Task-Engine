import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;

public class WebFrame extends JFrame {

    private static final int SCROLLPANE_WIDTH = 600;
    private static final int SCROLLPANE_HEIGHT = 600;
    private static final int UPDATE_TIME = 100;
    private static final String DEFAULT_THREAD_LIMIT = "4";
    private static final String FILENAME = "links.txt";

    private DefaultTableModel tableModel;
    private JButton singleFetchButton;
    private JButton concurrentFetchButton;
    private JTextField threadLimitField;
    private JLabel runningLabel;
    private JLabel completedLabel;
    private JLabel elapsedLabel;
    private JProgressBar progressBar;
    private JButton stopButton;

    private int runningWorkers = 0;
    private int completedWorkers = 0;
    private long startTime;
    private Timer timer;

    private Launcher launcher;
    private Semaphore fetchSemaphore;
    private final List<WebWorker> activeWorkers = new ArrayList<>();
    private final Object stopLock = new Object();
    private int currentRun = 0;

    public WebFrame() {
        super("WebLoader");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        setUpTable();

        JPanel controlsPanel = new JPanel();
        controlsPanel.setLayout(new BoxLayout(controlsPanel, BoxLayout.Y_AXIS));

        addSingleFetchButton(controlsPanel);
        addConcurrentFetchButton(controlsPanel);

        setUpLabels(controlsPanel);
        addProgressBar(controlsPanel);
        addStopsButton(controlsPanel);

        add(controlsPanel, BorderLayout.SOUTH);
        loadUrls();

        setUpTimer();
        setUpWindow();
    }

    private void setUpTable(){
        tableModel = new DefaultTableModel(new String[]{"url", "status"}, 0);
        JTable table = new JTable(tableModel);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setPreferredSize(new Dimension(SCROLLPANE_WIDTH, SCROLLPANE_HEIGHT));
        add(scrollPane, BorderLayout.CENTER);
    }

    private void addSingleFetchButton(JPanel controlsPanel) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT));
        singleFetchButton = new JButton("Single Thread Fetch");
        singleFetchButton.addActionListener(e -> startFetch(1));
        row.add(singleFetchButton);
        controlsPanel.add(row);
    }

    private void addConcurrentFetchButton(JPanel controlsPanel) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT));
        concurrentFetchButton = new JButton("Concurrent Fetch");
        threadLimitField = new JTextField(DEFAULT_THREAD_LIMIT, 3);

        concurrentFetchButton.addActionListener(e -> {
            try {
                int limit = Integer.parseInt(threadLimitField.getText());
                startFetch(limit);
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Please enter a valid thread limit.");
            }
        });

        row.add(concurrentFetchButton);
        row.add(threadLimitField);
        controlsPanel.add(row);
    }

    private void setUpLabels(JPanel controlsPanel) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT));
        runningLabel = new JLabel("Running: 0");
        completedLabel = new JLabel("Completed: 0");
        elapsedLabel = new JLabel("Elapsed: 0.00");

        row.add(runningLabel);
        row.add(Box.createRigidArea(new Dimension(10, 0)));
        row.add(completedLabel);
        row.add(Box.createRigidArea(new Dimension(10, 0)));
        row.add(elapsedLabel);
        controlsPanel.add(row);
    }

    private void addProgressBar(JPanel controlsPanel) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT));
        progressBar = new JProgressBar();
        progressBar.setStringPainted(true);
        row.add(progressBar);
        controlsPanel.add(row);
    }

    private void addStopsButton(JPanel controlsPanel) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT));
        stopButton = new JButton("Stop");
        stopButton.setEnabled(false);

        stopButton.addActionListener(e -> stopFetch());

        row.add(stopButton);
        controlsPanel.add(row);
    }

    private void setUpTimer() {
        timer = new Timer(UPDATE_TIME, e -> {
            long elapsed = System.currentTimeMillis() - startTime;
            elapsedLabel.setText(String.format("Elapsed: %.2f", elapsed / 1000.0));
        });
    }

    private void startFetch(int limit) {
        if (tableModel.getRowCount() == 0) return; // if file was empty
        currentRun++;
        synchronized (stopLock) {
            activeWorkers.clear();
        }

        updateStartElements();

        startTime = System.currentTimeMillis();
        timer.start();

        fetchSemaphore = new Semaphore(limit);
        launcher = new Launcher(currentRun);
        launcher.start();
    }

    private void updateStartElements(){
        runningWorkers = 0;
        completedWorkers = 0;

        for (int i = 0; i < tableModel.getRowCount(); i++) {
            tableModel.setValueAt("", i, 1);
        }

        singleFetchButton.setEnabled(false);
        concurrentFetchButton.setEnabled(false);
        stopButton.setEnabled(true);

        progressBar.setMaximum(tableModel.getRowCount());
        progressBar.setValue(0);
        runningLabel.setText("Running: 0");
        completedLabel.setText("Completed: 0");
    }

    private void stopFetch() {
        if (launcher != null) {
            launcher.interrupt();
        }

        synchronized (stopLock) {
            for (WebWorker worker : activeWorkers) {
                worker.interrupt();
            }
        }
    }

    public void workerStarted(int runId) {
        SwingUtilities.invokeLater(() -> {
            if (runId != currentRun) return;
            runningWorkers++;
            runningLabel.setText("Running: " + runningWorkers);
        });
    }

    public void workerFinished(int runId) {
        synchronized (stopLock) {
            if (runId == currentRun && fetchSemaphore != null) {
                fetchSemaphore.release();
            }
        }
        SwingUtilities.invokeLater(() -> {
            if (runId != currentRun) return;
            updateFinishedElements();
        });
    }

    private void updateFinishedElements(){
        runningWorkers--;
        completedWorkers++;
        runningLabel.setText("Running: " + runningWorkers);
        completedLabel.setText("Completed: " + completedWorkers);
        progressBar.setValue(completedWorkers);
        if (runningWorkers == 0) {
            noWorkerElementUpdates();
        }
    }

    public void launcherFinished(int runId) {
        SwingUtilities.invokeLater(() -> {
            if (runId != currentRun) return;
            runningWorkers--;
            runningLabel.setText("Running: " + runningWorkers);
            if (runningWorkers == 0) {
                noWorkerElementUpdates();
            }
        });
    }

    private void noWorkerElementUpdates(){
        timer.stop();
        long elapsed = System.currentTimeMillis() - startTime;
        elapsedLabel.setText(String.format("Elapsed: %.3f", elapsed / 1000.0));
        singleFetchButton.setEnabled(true);
        concurrentFetchButton.setEnabled(true);
        stopButton.setEnabled(false);
        progressBar.setValue(0);
    }

    public void updateRowStatus(int runId, int row, String status) {
        SwingUtilities.invokeLater(() -> {
            if (runId != currentRun) return;
            tableModel.setValueAt(status, row, 1);
        });
    }

    private class Launcher extends Thread {
        private final int runId;

        public Launcher(int runId) {
            this.runId = runId;
        }

        @Override
        public void run() {
            workerStarted(runId);
            try {
                for (int i = 0; i < tableModel.getRowCount(); i++) {
                    try {
                        fetchSemaphore.acquire();
                    } catch (InterruptedException e) {
                        break;
                    }
                    synchronized (stopLock) {
                        if (isInterrupted()) {
                            fetchSemaphore.release();
                            break;
                        }
                        String url = (String) tableModel.getValueAt(i, 0);
                        WebWorker worker = new WebWorker(url, i, WebFrame.this, runId);
                        activeWorkers.add(worker);
                        worker.start();
                    }
                }
            } finally {
                launcherFinished(runId);
            }
        }
    }

    private void loadUrls() {
        // My project is structured the way it finds the file like this,
        // if you change structure you may need to edit this below line too
        java.io.File file = new java.io.File(WebFrame.FILENAME);

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                tableModel.addRow(new String[]{line, ""});
            }
        } catch (IOException e) {
            System.err.println("Could not read " + file.getPath());
        }
    }

    private void setUpWindow() {
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(WebFrame::new);
    }
}