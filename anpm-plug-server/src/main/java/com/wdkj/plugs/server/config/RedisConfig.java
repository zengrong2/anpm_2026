package com.wdkj.plugs.server.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wdkj.plugs.core.util.RedisUtil;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.*;

/**
 * Redis配置类
 */
@Configuration
@ConditionalOnProperty(name = "redis.enable", havingValue = "true", matchIfMissing = true)
public class RedisConfig {

    /**
     * 普通对象使用的RedisTemplate（JSON序列化）
     */
    @Bean
    @Primary
    public RedisTemplate<String, Object> redisTemplate(
            RedisConnectionFactory factory,
            ObjectMapper objectMapper) {

        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);

        // 使用String序列化key
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);

        // 使用Jackson序列化value
        GenericJackson2JsonRedisSerializer jacksonSerializer =
                new GenericJackson2JsonRedisSerializer(objectMapper);
        template.setValueSerializer(jacksonSerializer);
        template.setHashValueSerializer(jacksonSerializer);

        template.setDefaultSerializer(jacksonSerializer);
        template.setEnableTransactionSupport(false);

        template.afterPropertiesSet();
        return template;
    }

    /**
     * 压缩数据专用的RedisTemplate
     */
    @Bean(name = "compressedRedisTemplate")
    public RedisTemplate<String, byte[]> compressedRedisTemplate(
            RedisConnectionFactory factory) {

        RedisTemplate<String, byte[]> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);

        // Key序列化器
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);

        // Value序列化器
        template.setValueSerializer(new ByteArrayRedisSerializer());
        template.setHashValueSerializer(new ByteArrayRedisSerializer());

        template.setDefaultSerializer(new ByteArrayRedisSerializer());
        template.setEnableTransactionSupport(false);

        template.afterPropertiesSet();
        return template;
    }

    /**
     * 自定义字节数组序列化器
     */
    public static class ByteArrayRedisSerializer implements RedisSerializer<byte[]> {

        @Override
        public byte[] serialize(byte[] bytes) throws SerializationException {
            return bytes == null ? null : bytes.clone();
        }

        @Override
        public byte[] deserialize(byte[] bytes) throws SerializationException {
            return bytes == null ? null : bytes.clone();
        }
    }

    /**
     * 创建RedisUtil实例
     */
    @Bean
    public RedisUtil redisUtil(
            ObjectMapper objectMapper,
            RedisTemplate<String, Object> redisTemplate,
            RedisTemplate<String, byte[]> compressedRedisTemplate) {
        return new RedisUtil(objectMapper, redisTemplate, compressedRedisTemplate);
    }
}