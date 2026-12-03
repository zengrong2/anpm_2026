package com.wdkj.plugs.nettool.consumer;

import com.wdkj.plugs.model.to.DialTestResult;
import com.wdkj.plugs.utils.cache.CacheUtil;
import com.wdkj.plugs.utils.json.JsonUtils;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.function.Consumer;


/**
 * @ClassName NetToolConsumer
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/8/4 15:59
 */
@Component
public class NetToolConsumer implements Consumer<String>{
    private static Logger log = LoggerFactory.getLogger(NetToolConsumer.class);


    @KafkaListener(topics = {"${spring.kafka.topic.receiveDialName:receiveDialTopics}"})
    public void onMessage(ConsumerRecord<?, ?> record){
       try {
           Object value = record.value();
           log.info("---------接收kafka-value:",value);
           if (Objects.nonNull(value)){
               DialTestResult dialTestResult = JsonUtils.json2pojo(String.valueOf(value), DialTestResult.class);
               CacheUtil.put(dialTestResult.getTokenId()+"_"+dialTestResult.getServeType(),dialTestResult,43200*1000);
           }
       }catch (Exception e){
           log.error("NetToolConsumer-onMessage-error:{}",e.getMessage(),e);
       }
    }



    @Override
    public void accept(String message) {
       log.info("---------接收kafka-value:{}",message);
       if (Objects.nonNull(message)){
           DialTestResult dialTestResult = JsonUtils.json2pojo(message, DialTestResult.class);
           CacheUtil.put(dialTestResult.getTokenId()+"_"+dialTestResult.getServeType(),dialTestResult,43200*1000);
       }
    }

}
