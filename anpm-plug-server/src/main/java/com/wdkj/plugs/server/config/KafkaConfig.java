package com.wdkj.plugs.server.config;


import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * @author wangqc
 */
@Configuration
public class KafkaConfig {
    @Value("${spring.kafka.bootstrap-servers:127.0.0.1}")
    private String bootstrapServers ;

    @Value("${spring.kafka.consumer.group-id-receive:anpmGroupReceive}")
    private String groupId ;

    @Value("${spring.kafka.consumer.properties.sasl.jaas.config:}")
    private String saslJaasConfig;

    @Value("${spring.kafka.consumer.max-poll-records:1000}")
    public int maxPollRecords;

    @Bean("kafkaConsumerProps")
    public Map<String, Object> getProps(){
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, true);
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,"latest");
        props.put(ConsumerConfig.AUTO_COMMIT_INTERVAL_MS_CONFIG,"1000");
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.RECONNECT_BACKOFF_MAX_MS_CONFIG, "86400000");  //最大重连时间为24小时
        props.put(ConsumerConfig.RECONNECT_BACKOFF_MS_CONFIG, "32000");    //5秒重新连接一次
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, maxPollRecords);
        props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, "300000");
        if (null != saslJaasConfig && !"".equals(saslJaasConfig)) {
            props.put("sasl.mechanism", "PLAIN");
            props.put("security.protocol", "SASL_PLAINTEXT");
            props.put("sasl.jaas.config", saslJaasConfig);
        }
        return props;
    }

}