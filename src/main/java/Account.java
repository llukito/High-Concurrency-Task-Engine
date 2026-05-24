// Account.java

/*
 Simple, thread-safe Account class encapsulates
 a balance and a transaction count.
*/
public class Account {
	private final int id;
	private int balance;
	private int transactions;

	public Account(int id, int balance) {
		this.id = id;
		this.balance = balance;
		transactions = 0;
	}

	public synchronized void update(int amount) {
		this.balance += amount;
		this.transactions++;
	}

	/**
	 * We will use this in testing to check the final balances.
	 * Also notice, that we use this at the end so one thread will
	 * be accessing it, but still making it syncronized is good style
	 */
	public synchronized int getBalance() {
		return balance;
	}

	@Override
	public String toString(){
		return "acct:" + id +" bal:" + balance + " trans:" + transactions;
	}
}
