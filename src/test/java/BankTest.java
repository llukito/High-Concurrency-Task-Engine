import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.io.File;
import java.io.PrintWriter;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.concurrent.CountDownLatch;

public class BankTest {

    @Test
    public void testBasicTransactions() throws Exception {
        File tempFile = File.createTempFile("mock-bank-data", ".txt");
        tempFile.deleteOnExit();

        try (PrintWriter out = new PrintWriter(tempFile)) {
            out.println("0 1 100");
            out.println("1 2 50");
        }

        Bank bank = new Bank();
        bank.processFile(tempFile.getAbsolutePath(), 4);

        assertEquals(900, bank.getAccount(0).getBalance());
        assertEquals(1050, bank.getAccount(1).getBalance());
        assertEquals(1050, bank.getAccount(2).getBalance());
        assertEquals(1000, bank.getAccount(3).getBalance());
    }

    @Test
    public void testTransactionDataAndToString() {
        Transaction t = new Transaction(5, 10, 250);

        assertEquals(5, t.from);
        assertEquals(10, t.to);
        assertEquals(250, t.amount);
        assertEquals("from:5 to:10 amt:250", t.toString());
    }

    @Test
    public void testAccountUpdateAndToString() {
        Bank bank = new Bank();
        Account acc = new Account(7, 1000);

        acc.update(500);
        assertEquals(1500, acc.getBalance());

        acc.update(-200);
        assertEquals(1300, acc.getBalance());

        assertEquals("acct:7 bal:1300 trans:2", acc.toString());
    }

    @Test
    public void testBankMainMethodTwoArgs() throws Exception {
        File tempFile = File.createTempFile("mock-bank-main-two-args", ".txt");
        tempFile.deleteOnExit();

        try (PrintWriter out = new PrintWriter(tempFile)) {
            out.println("0 1 100");
        }

        PrintStream originalOut = System.out;
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bos));

        try {
            Bank.main(new String[]{tempFile.getAbsolutePath(), "2"});
        } finally {
            System.setOut(originalOut);
        }
        
        String output = bos.toString();

        assertTrue(output.contains("acct:0 bal:900 trans:1"));
        assertTrue(output.contains("acct:1 bal:1100 trans:1"));
        assertTrue(output.contains("acct:2 bal:1000 trans:0"));
    }

    @Test
    public void testBankMainMethodSingleArg() throws Exception {
        File tempFile = File.createTempFile("mock-bank-main-single-arg", ".txt");
        tempFile.deleteOnExit();

        try (PrintWriter out = new PrintWriter(tempFile)) {
            out.println("2 3 500");
        }

        PrintStream originalOut = System.out;
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        System.setOut(new PrintStream(bos));

        try {
            Bank.main(new String[]{tempFile.getAbsolutePath()});
        } finally {
            System.setOut(originalOut);
        }
        
        String output = bos.toString();

        assertTrue(output.contains("acct:2 bal:500 trans:1"));
        assertTrue(output.contains("acct:3 bal:1500 trans:1"));
    }

    @Test
    public void testBankMainMethodNoArgs() {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        System.setOut(new PrintStream(bos));

        try {
            Bank.main(new String[]{});
            assertTrue(bos.toString().contains("Args: transaction-file [num-workers [limit]]"));
        } finally {
            System.setOut(originalOut);
        }
    }

    @Test
    public void testReadFileExceptionHandling() {
        Bank bank = new Bank();
        assertThrows(Exception.class, () -> {
            java.lang.reflect.Method readMethod = Bank.class.getDeclaredMethod("readFile", String.class);
            readMethod.setAccessible(true);
            try {
                readMethod.invoke(bank, "non_existent_file.txt");
            } catch (java.lang.reflect.InvocationTargetException e) {
                throw e.getCause();
            }
        });
    }

    @Test
    public void testWorkerInterruptedException() throws Exception {
        // For line coverage I will be interrupting thread to cover its catch too
        Bank bank = new Bank();

        java.lang.reflect.Method initMethod = Bank.class.getDeclaredMethod("initialize", int.class);
        initMethod.setAccessible(true);
        initMethod.invoke(bank, 1);

        Class<?> workerClass = Class.forName("Bank$Worker");
        java.lang.reflect.Constructor<?> ctor = workerClass.getDeclaredConstructors()[0];
        ctor.setAccessible(true);

        Thread worker = (Thread) ctor.newInstance(bank);
        worker.start();

        Thread.sleep(50);

        worker.interrupt();

        worker.join();
    }

    @Test
    public void testAllAccountBalancesAndTransactionCounts() throws Exception {
        File tempFile = File.createTempFile("all-accounts", ".txt");
        tempFile.deleteOnExit();
        try (PrintWriter out = new PrintWriter(tempFile)) {
            for (int i = 0; i < Bank.ACCOUNTS; i += 2) {
                out.println(i + " " + (i+1) + " 100");
                out.println((i+1) + " " + i + " 100");
            }
        }
        Bank bank = new Bank();
        bank.processFile(tempFile.getAbsolutePath(), 4);
        for (int i = 0; i < Bank.ACCOUNTS; i++) {
            assertEquals(1000, bank.getAccount(i).getBalance(), "Wrong balance for acct " + i);
            assertEquals("acct:" + i + " bal:1000 trans:2", bank.getAccount(i).toString());
        }
    }

    @Test
    public void testQueueIsEmptyAfterProcessing() throws Exception {
        File tempFile = File.createTempFile("queue-test", ".txt");
        tempFile.deleteOnExit();
        try (PrintWriter out = new PrintWriter(tempFile)) {
            out.println("0 1 100");
            out.println("1 2 50");
        }
        Bank bank = new Bank();
        bank.processFile(tempFile.getAbsolutePath(), 2);
        assertTrue(bank.getQueue().isEmpty());
    }

    @Test
    public void testCorrectThreadCountAndCompletion() throws Exception {
        File tempFile = File.createTempFile("thread-count", ".txt");
        tempFile.deleteOnExit();
        try (PrintWriter out = new PrintWriter(tempFile)) {
            out.println("0 1 100");
        }
        Bank bank = new Bank();
        int numWorkers = 5;
        bank.processFile(tempFile.getAbsolutePath(), numWorkers);

        java.lang.reflect.Field latchField = Bank.class.getDeclaredField("latch");
        latchField.setAccessible(true);
        CountDownLatch latch = (CountDownLatch) latchField.get(bank);
        assertEquals(0, latch.getCount(), "Latch not fully counted down, not all workers finished");
    }
}