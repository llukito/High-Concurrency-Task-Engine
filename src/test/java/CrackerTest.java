import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.MessageDigest;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.*;

public class CrackerTest {

    private final ByteArrayOutputStream outContent = new ByteArrayOutputStream();
    private final PrintStream originalOut = System.out;
    private final PrintStream originalErr = System.err;

    @BeforeEach
    public void setUpStreams() {
        System.setOut(new PrintStream(outContent));
    }

    @AfterEach
    public void restoreStreams() {
        System.setOut(originalOut);
        System.setErr(originalErr);
    }

    @Test
    public void testHexToStringAndToArray() {
        byte[] bytes = { (byte) 0xab, (byte) 0xcd, (byte) 0x12, (byte) 0x0f };
        String hexString = Cracker.hexToString(bytes);
        assertEquals("abcd120f", hexString);

        byte[] convertedBack = Cracker.hexToArray(hexString);
        assertArrayEquals(bytes, convertedBack);
    }

    @Test
    public void testMainNoArgs() throws Exception {
        Cracker.main(new String[]{});
        assertEquals("Args: target length [workers]\n", outContent.toString().replace("\r\n", "\n"));
    }

    @Test
    public void testMainOneArg() throws Exception {
        String expectedHash = Cracker.hexToString(MessageDigest.getInstance("SHA-1").digest("hello".getBytes()));
        Cracker.main(new String[]{"hello"});
        assertEquals(expectedHash + "\n", outContent.toString().replace("\r\n", "\n"));
    }

    @Test
    public void testCrackingWithTwoArgs() throws Exception {
        String hash = Cracker.hexToString(MessageDigest.getInstance("SHA-1").digest("a".getBytes()));
        Cracker.main(new String[]{hash, "1"});
        String output = outContent.toString().replace("\r\n", "\n");
        assertTrue(output.contains("a\nall done"));
    }

    @Test
    public void testCrackingWithThreeArgs() throws Exception {
        String hash = Cracker.hexToString(MessageDigest.getInstance("SHA-1").digest("hf".getBytes()));
        Cracker.main(new String[]{hash, "2", "4"});
        String output = outContent.toString().replace("\r\n", "\n");
        assertTrue(output.contains("hf\nall done"));
    }

    @Test
    public void testWorkerRangesByFindingLastCharacter() throws Exception {
        String hash = Cracker.hexToString(MessageDigest.getInstance("SHA-1").digest("!".getBytes()));
        Cracker.main(new String[]{hash, "1", "3"});
        String output = outContent.toString().replace("\r\n", "\n");
        assertTrue(output.contains("!\nall done"));
    }

    @Test
    public void testWorkerInterruption() throws Exception {
        PrintStream savedErr = System.err;
        System.setErr(new PrintStream(new ByteArrayOutputStream()));
        try {
            Cracker cracker = new Cracker();

            Method initMethod = Cracker.class.getDeclaredMethod("initialize", String.class, int.class, int.class);
            initMethod.setAccessible(true);
            initMethod.invoke(cracker, "86f7e437faa5a7fce15d1ddcb9eaeaea377667b8", 5, 1);

            Class<?> workerClass = Class.forName("Cracker$Worker");
            Constructor<?> constructor = workerClass.getDeclaredConstructors()[0];
            constructor.setAccessible(true);
            Thread worker = (Thread) constructor.newInstance(cracker, 0, Cracker.CHARS.length);

            worker.start();
            worker.interrupt();
            worker.join();

            Field latchField = Cracker.class.getDeclaredField("latch");
            latchField.setAccessible(true);
            CountDownLatch latch = (CountDownLatch) latchField.get(cracker);
            assertEquals(0, latch.getCount());
        } finally {
            System.setErr(savedErr); // Restore System.err
        }
    }

    @Test
    public void testCrackerEarlyExitWhenDone() throws Exception {
        Cracker cracker = new Cracker();

        Method initMethod = Cracker.class.getDeclaredMethod("initialize", String.class, int.class, int.class);
        initMethod.setAccessible(true);
        initMethod.invoke(cracker, "86f7e437faa5a7fce15d1ddcb9eaeaea377667b8", 1, 1);

        Field isDoneField = Cracker.class.getDeclaredField("isDone");
        isDoneField.setAccessible(true);
        isDoneField.set(cracker, true);

        Class<?> workerClass = Class.forName("Cracker$Worker");
        Constructor<?> constructor = workerClass.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        Thread worker = (Thread) constructor.newInstance(cracker, 0, Cracker.CHARS.length);

        worker.start();
        worker.join();

        Field passwordField = Cracker.class.getDeclaredField("foundPassword");
        passwordField.setAccessible(true);
        assertNull(passwordField.get(cracker));
    }

    @Test
    public void testWorkerRangesAreCorrectlyPartitioned() throws Exception {
        int total = Cracker.CHARS.length;
        int num = 2;

        int worker0Start = 0; // its "0/num" which is clearly zero so let's avoid warning
        int worker0End   = total / num;
        int worker1Start = total / num;
        int worker1End   = 2*total / num;

        assertEquals(0,  worker0Start);
        assertEquals(20, worker0End);
        assertEquals(20, worker1Start);
        assertEquals(40, worker1End);

        assertEquals('a', Cracker.CHARS[worker0Start]);
        assertEquals('t', Cracker.CHARS[worker0End - 1]);
        assertEquals('u', Cracker.CHARS[worker1Start]);
        assertEquals('!', Cracker.CHARS[worker1End - 1]);
    }
}