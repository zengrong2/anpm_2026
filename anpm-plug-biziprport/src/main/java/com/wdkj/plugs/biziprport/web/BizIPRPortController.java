package com.wdkj.plugs.biziprport.web;

import com.wdkj.plugs.biziprport.service.IBizIPRPortService;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.BizIPRPortQuery;
import com.wdkj.plugs.model.po.BizIpRPort;
import com.wdkj.plugs.utils.enu.MessageEnum;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/bizIpRPort")
public class BizIPRPortController extends MController {

    protected static final Logger logger = LoggerFactory.getLogger(BizIPRPortController.class);

    @Autowired
    private IBizIPRPortService bizIPRPortService;


    @PostMapping("/saveOrupdate")
    public Result<?> saveOrupdate(HttpServletRequest request, @RequestBody BizIpRPort bizIpRPort) {
        try {
            User user = Context.getCurrentUser(request);
//			if (user == null)
//			{
//				return new Result<>(MessageEnum.LOGIN_NO);
//			}
            return bizIPRPortService.saveOrupdate(bizIpRPort, user);
        } catch (Exception e) {
            logger.info("saveOrupdate,error={}", e.getMessage());
            e.printStackTrace();
        }
        return new Result<>(MessageEnum.FAIL);
    }


    @PostMapping("/query")
    public Result<?> query(HttpServletRequest request, @RequestBody(required = false) BizIPRPortQuery query) {
        try {
            if (query == null || CollectionUtils.isEmpty(query.getIpList())) {
                return new Result<>(MessageEnum.SUCCESS, Collections.EMPTY_LIST);
            }
            List<BizIpRPort> datas = bizIPRPortService.query(query);
            return new Result<>(MessageEnum.SUCCESS, datas);
        } catch (Exception e) {
            logger.info("query,error={}", e.getMessage());
            e.printStackTrace();
        }
        return new Result<>(MessageEnum.FAIL);
    }
}
