package com.wdkj.plugs.alarm.list.web;

import com.wdkj.plugs.alarm.list.service.FaultSSEService;
import com.wdkj.plugs.alarm.list.utils.ResultUtils;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.utils.enu.MessageEnum;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.async.DeferredResult;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;

/**
 * @作者: luosh
 * @创建时间: 2021/03/26
 * @描述:
 * @备注:
 */
@RestController
@RequestMapping("/faultSse")

public class FaultSSEController extends MController {
    protected static final Logger logger = LoggerFactory.getLogger(FaultSSEController.class);

    @Autowired
    private FaultSSEService faultSSEService;
    @Autowired
    private LocaleMessage localeMessage;

    /**
     * SSE订阅流
     *
     * @param request  连接请求对象
     * @param response 服务响应对象
     * @return 返回定义刷新数据（流）
     * @throws IOException 连接（服务）关闭、路由中断、网络错误
     */
    @ResponseBody
    @CrossOrigin(origins = {"http://localhost:63342", "*"})
    @GetMapping(value = "/stream", produces = "text/event-stream;charset=UTF-8")
    public DeferredResult<Object> stream(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            // FaultController.writeResult(response, MessageEnum.LOGIN_NO.lable());
//			user = new User(
//				1, "wdkj_super", "E10ADC3949BA59ABBE56E057F20F883E", 1609321299, 1
//			);
//			user.setOrgId(1);
            return null;
        }
        if (logger.isInfoEnabled()) {
            logger.info("SSE - URL: {}.", request.getRequestURL().toString());
            logger.info("SSE - QueryParams: {}.", request.getQueryString());
            logger.info("SSE - Protocol: {}:{}.", request.getProtocol(), request.getMethod());
            logger.info("SSE - Address: {}.", request.getRemoteAddr());
            logger.info("SSE - Host: {}.", request.getRemoteHost());
            logger.info("SSE - Port: {}.", request.getRemotePort());
            logger.info("SSE - AuthType: {}.", request.getAuthType());
        }
        response.setContentType("text/event-stream");
        response.setHeader("Cache-Control", "no-cache");
        response.setCharacterEncoding("UTF-8");
        response.setStatus(200);
        this.faultSSEService.removeErrorResponse();
        this.faultSSEService.addEventStream(response);
        return new DeferredResult<Object>(40 * 1000L);
    }

    /**
     * SSE消息推送
     * <p>JSON对象推送请转换为JSON字符串在进行BASE64字符编码</p>
     * <p>中文消息若出现乱码可进行UTF-8编码</p>
     * <p>英文冒号（:）、ASCII码回车换行符（\r\n）自行进行编码处理</p>
     *
     * @param message 消息文本字符串
     * @return 返回消息推送结果
     */
    @PostMapping("/sendMessage")

    public Result<String> sendMessage(HttpServletRequest request, String message) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        logger.info("SSE send message: {}.", message);
        if (StringUtils.isNotBlank(message)) {
            return ResultUtils.OK(localeMessage.getMessage("alarm.SSEMessageh") + ":" + this.faultSSEService.transmitData(message));
        }
        return ResultUtils.FAIL(localeMessage.getMessage("alarm.SSEEmpty"));
    }

}
