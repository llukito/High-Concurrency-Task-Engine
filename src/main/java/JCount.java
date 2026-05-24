// JCount.java

/*
 Basic GUI/Threading exercise.
*/

import javax.swing.*;
import java.awt.*;

public class JCount extends JPanel {

	private static final String DEFAULT_TARGET = "100000000";
	private static final String START_NUM = "0";
	private static final int VERTICAL_SPACE = 5;
	private static final int VERTICAL_SPACE_AT_BOTTOM = 40;
	private static final int UPDATE_INTERVAL = 10000;
	private static final int SLEEP_TIME = 100;

	private final JTextField targetField;
	private final JLabel countLabel;
    private volatile Worker workerThread = null;

	public JCount() {
		// Set the JCount to use Box layout
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

		// (defaulted to 100,000,000)
		targetField = new JTextField(DEFAULT_TARGET);

		countLabel = new JLabel(START_NUM);

        JButton startButton = new JButton("Start");
        JButton stopButton = new JButton("Stop");

		addElementsOnCanvas(startButton, stopButton);

		startButton.addActionListener(e -> startCounting());
		stopButton.addActionListener(e -> stopCounting());

	}

	private void addElementsOnCanvas(JButton startButton, JButton stopButton){
		add(targetField);
		add(Box.createRigidArea(new Dimension(0, VERTICAL_SPACE)));

		add(countLabel);
		add(Box.createRigidArea(new Dimension(0, VERTICAL_SPACE)));

		add(startButton);
		add(Box.createRigidArea(new Dimension(0, VERTICAL_SPACE)));

		add(stopButton);
		add(Box.createRigidArea(new Dimension(0, VERTICAL_SPACE_AT_BOTTOM)));
	}

	private void stopCounting() {
		if(workerThread != null){
			workerThread.interrupt();
		}
	}

	private void startCounting() {
		if(workerThread != null){
			workerThread.interrupt();
		}

		try {
			int target = Integer.parseInt(targetField.getText());
			if (target < 0) {
				JOptionPane.showMessageDialog(this, "Target must be non-negative.");
				targetField.setText(DEFAULT_TARGET);
				countLabel.setText(START_NUM);
				return;
			}
			workerThread = new Worker(target);
			workerThread.start();
		} catch (NumberFormatException e) {
			JOptionPane.showMessageDialog(this, "Please enter a valid integer for the target.");
			targetField.setText(DEFAULT_TARGET);
			countLabel.setText(START_NUM);
			workerThread = null;
		}
	}

	private class Worker extends Thread {
		private final int target;

		public Worker(int target) {
			this.target = target;
		}

		@Override
		public void run() {
			int currentCount = 0;

			try {
				// I use long here so INT.MAX won't cause the overflow
				for(long i = 0; i <= target; i++) {
					if (isInterrupted()) {
						System.out.println("Counting was stopped at: " + currentCount);
						return;
					}

					currentCount = (int)i;

					if (i % UPDATE_INTERVAL == 0) {
						final int count = currentCount; // invokeLater requires it to be final
						SwingUtilities.invokeLater(() -> countLabel.setText(Integer.toString(count)));
						Thread.sleep(SLEEP_TIME); // to make it visible
					}
				}

				if(target % UPDATE_INTERVAL != 0){
					SwingUtilities.invokeLater(() -> countLabel.setText(Integer.toString(target)));
				}
			} catch (InterruptedException e) {
				System.out.println("Counting was stopped at: " + currentCount);
			}
		}
	}

	private static void createAndShowGUI() {
		JFrame frame = new JFrame("The Count");
		frame.setLayout(new BoxLayout(frame.getContentPane(), BoxLayout.Y_AXIS));
		frame.add(new JCount());
		frame.add(new JCount());
		frame.add(new JCount());
		frame.add(new JCount());
		frame.pack();
		frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		frame.setVisible(true);
	}

	static public void main(String[] args)  {
		SwingUtilities.invokeLater(JCount::createAndShowGUI);
	}
}
