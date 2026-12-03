package com.wdkj.plugs.phystopo.kafka;


import cn.hutool.core.thread.ThreadUtil;
import com.wdkj.plugs.phystopo.consumer.PhyTopoConsumer;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import jakarta.annotation.Resource;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.poi.ss.formula.functions.T;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

@Component
public class PhytopoKafka implements InitializingBean, DisposableBean {

    @Resource(name = "kafkaConsumerProps")
    private Map<String, Object> props;

    @Value("${spring.kafka.topic.lldpSync:LLDP_SYNC}")
    private String topic;

    @Autowired
    private PhyTopoConsumer phyTopoConsumer;

    public void init(Consumer<String> consumer) {
        Map<String, Object> props2 = new HashMap<>(props);
        KafkaConsumer<String, String> stringStringKafkaConsumer = new KafkaConsumer<>(props2);
        stringStringKafkaConsumer.subscribe(Collections.singletonList(topic));
        //创建消费者线程
        KafkaConsumerThread kafkaConsumerThread = new KafkaConsumerThread(stringStringKafkaConsumer, consumer);
        kafkaConsumerThread.start();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
		TreadPoolUtil.getInstance().getExecutor().execute(() -> {
			init(phyTopoConsumer);
		});
    }

	@Override
	public void destroy() throws Exception {
		TreadPoolUtil.getInstance().shutdown();
	}
}
