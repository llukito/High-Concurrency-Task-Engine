// Cracker.java
/*
 Generates SHA hashes of short strings in parallel.
*/

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;

public class Cracker {
	// Array of chars used to produce strings
	public static final char[] CHARS = "abcdefghijklmnopqrstuvwxyz0123456789.,-!".toCharArray();
	private static final String ALGORITHM = "SHA-1";

	private CountDownLatch latch;
	private volatile boolean isDone = false;
	private volatile String foundPassword = null;
	private byte[] targetHashBytes = null;
	private int len = 0;

	private class Worker extends Thread {

		private final int idxStart;
		private final int idxEnd;

		public Worker(int idxStart, int idxEnd) {
			this.idxStart = idxStart;
			this.idxEnd = idxEnd;
		}

		private void crackRecursively(String candidate, MessageDigest md) throws InterruptedException {
			if (isDone) {
				return;
			}

			if (Thread.currentThread().isInterrupted()) {
				throw new InterruptedException("Worker thread was interrupted");
			}

			byte[] hashBytes = md.digest(candidate.getBytes());

			if (Arrays.equals(hashBytes, targetHashBytes)) {
				foundPassword = candidate;
				isDone = true;
				return;
			}

			if (candidate.length() < len) {
				for (char c : CHARS) {
					if (isDone) {
						return;
					}
					crackRecursively(candidate + c, md);
				}
			}
		}

		public void run() {
			try {
				MessageDigest md = MessageDigest.getInstance(ALGORITHM);
				for (int i = idxStart; i < idxEnd; i++) {
					if (isDone) {
						break;
					}
					String candidate = String.valueOf(CHARS[i]);
					crackRecursively(candidate, md);
				}
			} catch (InterruptedException | NoSuchAlgorithmException e) {
				e.printStackTrace();
			} finally {
				latch.countDown();
			}
		}
	}

	/*
	 Given a byte[] array, produces a hex String,
	 such as "234a6f". with 2 chars for each byte in the array.
	 (provided code)
	*/
	public static String hexToString(byte[] bytes) {
		StringBuilder buff = new StringBuilder();
        for (int aByte : bytes) {
            int val = aByte;
            val = val & 0xff;  // remove higher bits, sign
            if (val < 16) buff.append('0'); // leading 0
            buff.append(Integer.toString(val, 16));
        }
		return buff.toString();
	}
	
	/*
	 Given a string of hex byte values such as "24a26f", creates
	 a byte[] array of those values, one byte value -128..127
	 for each 2 chars.
	 (provided code)
	*/
	public static byte[] hexToArray(String hex) {
		byte[] result = new byte[hex.length()/2];
		for (int i=0; i<hex.length(); i+=2) {
			result[i/2] = (byte) Integer.parseInt(hex.substring(i, i+2), 16);
		}
		return result;
	}

	private void executeCracking(String targ, int len, int num) {
		initialize(targ, len, num);

		startThreads(num);

		waitForThreads();

		printResult();
	}

	private void initialize(String targ, int len, int num){
		latch = new CountDownLatch(num);
		this.targetHashBytes = hexToArray(targ);
		this.len = len;
	}

	private void startThreads(int num){
		for(int i = 0; i < num; i++) {
			int start = i * CHARS.length / num;
			int end = (i + 1) * CHARS.length / num;
			Worker worker= new Worker(start, end);
			worker.start();
		}
	}

	private void waitForThreads(){
		try {
			latch.await();
		} catch (InterruptedException e) {
			throw new RuntimeException(e);
		}
	}

	private void printResult(){
		if (foundPassword != null) {
			System.out.println(foundPassword);
		}
		System.out.println("all done");
	}

	public static void main(String[] args) throws NoSuchAlgorithmException {
		if(args.length == 0) {
			System.out.println("Args: target length [workers]");
			return;
		} else if (args.length == 1) {
			// here we assume user typed actual password and wants to see its hash
			MessageDigest md = MessageDigest.getInstance(ALGORITHM);
			byte[] hashBytes = md.digest(args[0].getBytes());
			System.out.println(hexToString(hashBytes));
			return;
		}

		// in this case user passes hash, max length and num threads,
		// we so actually execute cracking

		String targ = args[0];
		int len = Integer.parseInt(args[1]);
		int num = 1;
		if (args.length>2) {
			num = Integer.parseInt(args[2]);
		}

		Cracker cracker = new Cracker();
		cracker.executeCracking(targ, len, num);
	}

}
