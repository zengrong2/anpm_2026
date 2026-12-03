package com.wdkj.plugs.alarm.list.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.server.standard.ServerEndpointExporter;

/***
 *
 * @author zxq(956607644@qq.com)
 * @date 2024/5/16 16:36
 */
@Component
@Configuration
public class WebSocketConfig {

    protected static final Logger logger = LoggerFactory.getLogger(WebSocketConfig.class);

    //这个bean的注册,用于扫描带有@ServerEndpoint的注解成为websocket  ,如果你使用外置的tomcat就不需要该配置文件
    @Bean
    public ServerEndpointExporter serverEndpointExporter() {
        return new ServerEndpointExporter();
    }

//    @Scheduled(cron = "0/15 * * * * ?")
//    private void configureTasks() {
//        try {
//            FaultWebSocketServer webSocketServer = new FaultWebSocketServer();
//            webSocketServer.sendMessageToAll(null);
//        } catch (Exception e) {
//            logger.error("有新故障产生，调用websocket失败,error=>", e);
//        }
//    }

}
