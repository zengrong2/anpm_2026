package com.wdkj.plugs.phystopo.kafka;


import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;

import java.time.Duration;
import java.util.function.Consumer;

public class KafkaConsumerThread extends Thread {


	private long interval = 1000;

	public final KafkaConsumer<String, String> kafkaConsumer;

	public final Consumer<String> consumer;

	KafkaConsumerThread(KafkaConsumer<String, String> kafkaConsumer, Consumer<String> consumer) {
		this.kafkaConsumer = kafkaConsumer;
		this.consumer = consumer;
	}

	@Override
	public void run() {
		while (true) {
			try {
				if (isInterrupted()) {
					throw new InterruptedException();
				}
				ConsumerRecords<String, String> poll = kafkaConsumer.poll(Duration.ofMillis(100));
				for (ConsumerRecord<String, String> record : poll) {
					consumer.accept(record.value());
				}
			} catch (Exception e) {
				e.printStackTrace();
			} finally {
				try {
					Thread.sleep(interval);
				} catch (InterruptedException e) {
					e.printStackTrace();
				}
			}
		}
	}

}
