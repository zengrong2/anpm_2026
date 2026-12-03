package com.wdkj.plugs.nettool.kafka;


import com.wdkj.plugs.nettool.consumer.NetToolConsumer;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

@Component
public class StartKafka implements InitializingBean {

	@Resource(name = "kafkaConsumerProps")
	private Map<String,Object> props;

	@Value("${spring.kafka.topic.receiveDialName:receiveDialTopics}")
	private String topic ;

	public void init(Consumer<String> consumer) {
		Map<String,Object> props2 = new HashMap<>(props);
		KafkaConsumer<String, String> stringStringKafkaConsumer = new KafkaConsumer<>(props2);
		stringStringKafkaConsumer.subscribe(Collections.singletonList(topic));
		//创建消费者线程
		KafkaConsumerThread kafkaConsumerThread = new KafkaConsumerThread(stringStringKafkaConsumer,consumer);
		kafkaConsumerThread.start();
	}
	@Override
	public void afterPropertiesSet() throws Exception {
		new Thread(()->{
			init(new NetToolConsumer());
		}).start();
	}
}
