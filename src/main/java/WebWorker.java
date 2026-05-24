import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.Date;

public class WebWorker extends Thread {

    private static final int CONNECT_TIMEOUT = 5000;
    private static final int SLEEP_TIME = 100;
    private static final int SIZE = 1000;

    private final String urlString;
    private final int row;
    private final WebFrame gui;
    private final int runId;

    public WebWorker(String urlString, int row, WebFrame gui, int runId) {
        this.urlString = urlString;
        this.row = row;
        this.gui = gui;
        this.runId = runId;
    }

    @Override
    public void run() {
        gui.workerStarted(runId);
        try {
            download();
        } finally {
            gui.workerFinished(runId);
        }
    }

    private void download() {
        long startTime = System.currentTimeMillis();

        try {
            URL url = new URL(urlString);
            URLConnection connection = url.openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT);
            connection.connect();

            try (InputStream input = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(input))) {

                char[] array = new char[SIZE];
                int len;
                StringBuilder contents = new StringBuilder(SIZE);

                while ((len = reader.read(array, 0, array.length)) > 0) {
                    if (isInterrupted()) {
                        throw new InterruptedException();
                    }
                    contents.append(array, 0, len);
                    // warning says its busy waiting, but it's not as task specified
                    Thread.sleep(SLEEP_TIME);
                }

                long elapsed = System.currentTimeMillis() - startTime;
                String timeStr = new SimpleDateFormat("HH:mm:ss").format(new Date());
                String status = timeStr + " " + elapsed + "ms " + contents.length() + " bytes";

                gui.updateRowStatus(runId, row, status);
            }

        } catch (IOException e) {
            gui.updateRowStatus(runId, row, "err");
        } catch (InterruptedException exception) {
            gui.updateRowStatus(runId, row, "interrupted");
        }
    }
}