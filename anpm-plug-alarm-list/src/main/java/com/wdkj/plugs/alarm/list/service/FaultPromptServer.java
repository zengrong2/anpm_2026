package com.wdkj.plugs.alarm.list.service;

import com.wdkj.plugs.model.bo.MessagePromptQuery;

import java.util.List;
import java.util.Map;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/7/18
 * 描述：
 */
public interface FaultPromptServer {

    List<Map<String, Object>> transformInterrupt(List<Map<String, Object>> bro, String currentTokenId);

    List<Map<String, Object>> transformDeterioration(List<Map<String, Object>> deg, String currentTokenId);

    List<Map<String, Object>> transformOther(List<Map<String, Object>> hint, String currentTokenId);


    void clearAll();

    void clear(String currentTokenId);


    Integer getParamById(String currentTokenId);

    Integer getParamByBrominId(String currentTokenId);

    Integer getParamByDegminId(String currentTokenId);

    void cancelPrompt(MessagePromptQuery prompt, String currentToken);

    MessagePromptQuery getPrompt(Integer userId);

    void clearOther(String currentTokenId);

    void clearDeterioration(String currentTokenId);

    void clearInterrupt(String currentTokenId);
}
