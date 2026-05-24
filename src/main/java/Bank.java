// Bank.java

/*
 Creates a bunch of accounts and uses threads
 to post transactions to the accounts concurrently.
*/

import java.io.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;

public class Bank {
	public static final int ACCOUNTS = 20;	 // number of accounts
	private static final int START_BUDGET = 1000;
	public static final int QUEUE_CAPACITY = 100;

	private Account[] accounts;
	private ArrayBlockingQueue<Transaction> queue;
	private CountDownLatch latch;

	// inner class of Worker
	private class Worker extends Thread {
		public void run() {
			try {
				while (true) {
					Transaction t = queue.take();

					// Check termination signal (Replaces Interruption as task specified)
					if (t.amount == 0 && t.from == -1 && t.to == -1) {
						break;
					}

					accounts[t.from].update(-t.amount);
					accounts[t.to].update(t.amount);
				}
			} catch (InterruptedException e) {
				e.printStackTrace();
			} finally {
				latch.countDown();
			}
		}
	}

	/*
	 Reads transaction data (from/to/amt) from a file for processing.
	 (provided code)
	 */
	private void readFile(String file) {
			try(BufferedReader reader = new BufferedReader(new FileReader(file))) {
			
			// Use stream tokenizer to get successive words from file
			StreamTokenizer tokenizer = new StreamTokenizer(reader);
			
			while (true) {
				int read = tokenizer.nextToken();
				if (read == StreamTokenizer.TT_EOF) break;  // detect EOF
				int from = (int)tokenizer.nval;
				
				tokenizer.nextToken();
				int to = (int)tokenizer.nval;
				
				tokenizer.nextToken();
				int amount = (int)tokenizer.nval;

				queue.put(new Transaction(from, to, amount));
			}
		}
		catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException("Error reading file", e);
		}
	}

	/*
	 Processes one file of transaction data
	 -fork off workers
	 -read file into the buffer
	 -wait for the workers to finish
	*/
	public void processFile(String file, int numWorkers) {
		initialize(numWorkers);

		for(int i = 0; i < numWorkers; i++){
			Worker worker = new Worker();
			worker.start();
		}

		readFile(file);

		sendTerminationSignals(numWorkers);

		// we wait for workers to finish
        try {
            latch.await();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }

		printFinalBalances();
	}

	private void initialize(int numWorkers){
		accounts = new Account[ACCOUNTS];
		for(int i = 0; i < ACCOUNTS; i++) {
			accounts[i] = new Account(i, START_BUDGET);
		}

		queue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
		latch = new CountDownLatch(numWorkers);
	}

	private void sendTerminationSignals(int numWorkers) {
		for(int i = 0; i < numWorkers; i++) {
			try {
				queue.put(new Transaction(-1, -1, 0)); // termination signal
			} catch (InterruptedException e) {
				e.printStackTrace();
			}
		}
	}

	private void printFinalBalances() {
		for(int i = 0; i < ACCOUNTS; i++) {
			System.out.println(accounts[i]);
		}
	}

	// Our helper methods for testing
	public Account getAccount(int id) {
		return accounts[id];
	}
	
	public ArrayBlockingQueue<Transaction> getQueue() {
		return queue;
	}

	/*
	 Looks at commandline args and calls Bank processing.
	*/
	public static void main(String[] args) {
		// deal with command-lines args
		if (args.length == 0) {
			System.out.println("Args: transaction-file [num-workers [limit]]");
			return;
		}
		
		String file = args[0];
		
		int numWorkers = 1;
		if (args.length >= 2) {
			numWorkers = Integer.parseInt(args[1]);
		}

		Bank bank = new Bank();
		bank.processFile(file, numWorkers);
	}
}
