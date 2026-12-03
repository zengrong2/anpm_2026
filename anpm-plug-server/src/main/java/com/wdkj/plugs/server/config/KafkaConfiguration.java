package com.wdkj.plugs.server.config;

import java.util.*;

import org.apache.kafka.clients.CommonClientConfigs;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartitionInfo;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.KafkaListenerContainerFactory;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer;

@Configuration
@EnableKafka
public class KafkaConfiguration implements InitializingBean {

	private final Logger logger = LoggerFactory.getLogger(this.getClass());

	@Value("${spring.kafka.bootstrap-servers}")
	public String brokerList; // = "10.143.132.68:2181";

	@Value("${spring.kafka.topic.sendDialName:sendDialTopic}")
	public String sendDialTopic; // = "Topic";

	@Value("${spring.kafka.topic.replicationFactor:1}")
	private short replications;

	@Value("${spring.kafka.topic.receiveDialName:receiveDialTopic}")
	public String receiveDialTopic; // = "Topic";

	@Value("${spring.kafka.topic.numPartitions}")
	public int numPartitions;

	@Value("${spring.kafka.consumer.group-id:anpmGroup}")
	public String groupId;

	@Value("${spring.kafka.consumer.max-partition-fetch-bytes}")
	public int maxPartitionFetchBytes;

	@Value("${spring.kafka.consumer.enable-auto-commit}")
	private boolean enableAutoCommit;

	@Value("${spring.kafka.consumer.auto-commit-interval}")
	private int autoCommitInterval;
	// enable-auto-commit

	@Value("${spring.kafka.consumer.session-timeout}")
	private int sessionTimeout;

	@Value("${spring.kafka.consumer.max-poll-records}")
	public int maxPollRecords;

	@Value("${spring.kafka.consumer.max-poll-interval}")
	private int maxPollInterval;

//	@Value("${spring.kafka.consumer.properties.sasl.jaas.config:}")
	private String saslJaasConfig = "org.apache.kafka.common.security.plain.PlainLoginModule required username='admin' password='admin-2021';";

	@Value("${spring.kafka.producer.batch-size:16384}")
	private int batchSize;

	@Value("${spring.kafka.producer.buffer.memory:90000000}")
	private int bufferMemory;
	
	@Value("${spring.kafka.producer.max.request.size:1048576}")
	public int maxRequestSize;
	
	/**
	 * Producer Template 配置
	 */
	@Bean(name = "kafkaTemplate")
	public KafkaTemplate<String, String> kafkaTemplate() {
		return new KafkaTemplate<>(producerFactory());
	}
	/**
	 * Producer 工厂配置
	 */
	@Bean
	public ProducerFactory<String, String> producerFactory() {
		return new DefaultKafkaProducerFactory<>(producerConfigs());
	}

	/**
	 * 生产者
	 * @return
	 */
	@Bean
	public Map<String, Object> producerConfigs() {
		Map<String, Object> props = new HashMap<>(12);
		// 指定多个kafka集群多个地址
		props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, brokerList);

		// 重试次数，0为不启用重试机制
		props.put(ProducerConfig.RETRIES_CONFIG, 0);
		// 同步到副本, 默认为1
		// acks=0 把消息发送到kafka就认为发送成功
		// acks=1 把消息发送到kafka leader分区，并且写入磁盘就认为发送成功
		// acks=all 把消息发送到kafka leader分区，并且leader分区的副本follower对消息进行了同步就任务发送成功
		props.put(ProducerConfig.ACKS_CONFIG, "0");

		// 生产者空间不足时，send()被阻塞的时间，默认60s
		// props.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, 6000);
		// 控制批处理大小，单位为字节
		props.put(ProducerConfig.BATCH_SIZE_CONFIG, batchSize);
		// 批量发送，延迟为1毫秒，启用该功能能有效减少生产者发送消息次数，从而提高并发量
		props.put(ProducerConfig.LINGER_MS_CONFIG, 1);
		// 生产者可以使用的总内存字节来缓冲等待发送到服务器的记录
		props.put(ProducerConfig.BUFFER_MEMORY_CONFIG, bufferMemory);
		// 消息的最大大小限制,也就是说send的消息大小不能超过这个限制, 默认1048576(1MB)
		props.put(ProducerConfig.MAX_REQUEST_SIZE_CONFIG, maxRequestSize);
		// 键的序列化方式
		props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
		// 值的序列化方式
		props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
		// 压缩消息，支持四种类型，分别为：none、lz4、gzip、snappy，默认为none。
		// 消费者默认支持解压，所以压缩设置在生产者，消费者无需设置。
		props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "none");

		props.put(ProducerConfig.RECONNECT_BACKOFF_MAX_MS_CONFIG, "86400000"); // 最大重连时间为24小时
		props.put(ProducerConfig.RECONNECT_BACKOFF_MS_CONFIG, "32000"); // 5秒重新连接一次

		if (null != saslJaasConfig && !"".equals(saslJaasConfig)) {
			props.put("sasl.mechanism", "PLAIN");
			props.put("security.protocol", "SASL_PLAINTEXT");
			props.put("sasl.jaas.config", saslJaasConfig);
			logger.info("#### Kafka sasl,sasl.jaas.config={}", saslJaasConfig);
		}
		return props;
	}


	@Bean
	public KafkaListenerContainerFactory<ConcurrentMessageListenerContainer<String, String>> kafkaListenerContainerFactory() {
		ConcurrentKafkaListenerContainerFactory<String, String> factory = new ConcurrentKafkaListenerContainerFactory<>();
		factory.setConsumerFactory(consumerFactory());
		factory.getContainerProperties().setPollTimeout(1500);
		return factory;
	}
	@Bean
	public ConsumerFactory<String, String> consumerFactory() {
		return new DefaultKafkaConsumerFactory<>(customerConfigs());
	}
	/**
	 * kafka监听
	 * @return
	 */
//	@Bean
//	public NetToolConsumer listener() {
//		return new NetToolConsumer();
//	}

	/**
	 * 消费者
	 * @return
	 */
	public Map<String, Object> customerConfigs()
	{
		Map<String, Object> props = new HashMap<>(12);
		props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, brokerList);
		props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
		props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, enableAutoCommit);// 自动位移提交
		props.put(ConsumerConfig.AUTO_COMMIT_INTERVAL_MS_CONFIG, autoCommitInterval);// 自动位移提交间隔时间
		props.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, sessionTimeout);// 消费组失效超时时间
		props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");// 位移丢失和位移越界后的恢复起始位置
		props.put(ConsumerConfig.MAX_PARTITION_FETCH_BYTES_CONFIG, maxPartitionFetchBytes);
		props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, maxPollRecords);
		props.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, maxPollInterval);
		props.put(ConsumerConfig.RECONNECT_BACKOFF_MAX_MS_CONFIG, "86400000"); // 最大重连时间为24小时
		props.put(ConsumerConfig.RECONNECT_BACKOFF_MS_CONFIG, "32000"); // 5秒重新连接一次
		props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
		props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());

		if (null != saslJaasConfig && !"".equals(saslJaasConfig)) {
			props.put("sasl.mechanism", "PLAIN");
			props.put("security.protocol", "SASL_PLAINTEXT");
			props.put("sasl.jaas.config", saslJaasConfig);
		}
		return props;
	}
	private AdminClient adminClient;
	@Override
	public void afterPropertiesSet() {
		Properties properties = new Properties();
		properties.put(CommonClientConfigs.BOOTSTRAP_SERVERS_CONFIG, brokerList);
		if (null != saslJaasConfig && !"".equals(saslJaasConfig)) {
			properties.put("sasl.mechanism", "PLAIN");
			properties.put("security.protocol", "SASL_PLAINTEXT");
			properties.put("sasl.jaas.config", saslJaasConfig);
		}
		adminClient = KafkaAdminClient.create(properties);
		// 检查心主题和分区
		adminClient.listTopics().names().whenComplete((strings, throwable) -> {
			logger.info("#### Current Topic:{}", strings);
			List<String> newTopics = Arrays.asList(sendDialTopic,receiveDialTopic,sendDialTopic);// .split(",")
			Iterator<String> iterator = newTopics.iterator();
			while (iterator.hasNext()) {
				String str = iterator.next();
				if (!strings.isEmpty() && strings.contains(str))
					iterator.remove();
			}
			if (!newTopics.isEmpty()) {
				logger.info("####Create Topic:{}", newTopics);
				List<NewTopic> newTopicList = new ArrayList<>();
				for (String ntp : newTopics) {
					NewTopic newTopic = new NewTopic(ntp, numPartitions, replications);
					newTopicList.add(newTopic);
				}
				adminClient.createTopics(newTopicList);
			}
			// 已存在的topic检查分区
			adminClient.describeTopics(strings).all().whenComplete((descriptionMap, throwable1) -> {

				for (Map.Entry<String, TopicDescription> entry : descriptionMap.entrySet()) {
					List<TopicPartitionInfo> tps = entry.getValue().partitions();
					logger.info("#### Topic:{},Description:{}", entry.getKey(), tps);
					if (tps.size() < numPartitions) {
						logger.info("#### Extension Partitions:{}", entry.getKey());
						// 注意创建方式
						NewPartitions newPartitions = NewPartitions.increaseTo(numPartitions);
						Map<String, NewPartitions> partitionsMap = new HashMap<>(12);
						partitionsMap.put(entry.getKey(), newPartitions);
						adminClient.createPartitions(partitionsMap);
					}
				}
			});
		});
	}
}