package com.wdkj.plugs.message.web;


import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.message.service.IMessageService;
import com.wdkj.plugs.model.bo.MessageQuery;
import com.wdkj.plugs.model.po.MessagePo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.string.StringUtils;




import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @作者: liupan
 * @创建时间: 2021/7/21<br>
 */
@RestController
@RequestMapping(value = "message")

public class MessageController extends MController {

    private static Logger logger = LoggerFactory.getLogger(MessageController.class);
    @Autowired
    private IMessageService messageService;

    /**
     * 列表查询
     *
     * @param request
     * @return
     */
    /*@PostMapping("/list")
    
    
    public Result<?> list(@RequestBody MessageQuery messageQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isNotEmpty(messageQuery.getKeyFiled())){
                messageQuery.setKeyFiled(messageQuery.getKeyFiled().trim());
            }
            PageList<MessagePo> list = messageService.list(user, messageQuery);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), messageQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("Query message List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }*/

    /**
     * 列表查询
     *
     * @param request
     * @return
     */
    @PostMapping("/list")
    
    
    public Result<?> list(@RequestBody MessageQuery messageQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isNotEmpty(messageQuery.getKeyFiled())){
                messageQuery.setKeyFiled(messageQuery.getKeyFiled().trim());
            }
            Map<String, Object> pageList = new HashMap<>(12);
            pageList = messageService.listMapPage(user, messageQuery);
            return new Result<>(MessageEnum.SUCCESS, pageList);
        } catch (Exception e) {
            logger.error("Query message List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/delete")
    
    
    public Result<?> delete(String ids, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()) {
                return new Result<>(MessageEnum.FAIL, resultCk.getMsg());
            }

            List<Integer> idList = ListUtils.StringToList(ids);
            for (Integer id : idList) {
                MessagePo messagePo = messageService.getById(id);
                if (messagePo == null) {
                    return new Result<>(MessageEnum.INVALID_DATA);
                }
            }

            return messageService.delete(ids);
        } catch (Exception e) {
            logger.error("delete message Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/resend")
//	
    
    public Result<?> resend(String id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isEmpty(id)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            messageService.resend(id);
            LogContent data = new LogContent();
            data.setId(id);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("delete message Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


}
