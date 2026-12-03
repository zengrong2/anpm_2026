package com.wdkj.plugs.allocationlistfields.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.allocationlistfields.service.IAllocationListFieldsService;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.AllocationListFieldsQuery;
import com.wdkj.plugs.model.bo.BackgroundImageQuery;
import com.wdkj.plugs.model.po.AllocationList;
import com.wdkj.plugs.model.po.BackgroundImage;
import com.wdkj.plugs.model.po.QueryAllocationList;
import com.wdkj.plugs.model.vo.AllocationListVo;
import com.wdkj.plugs.model.vo.BackgroundImageVo;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/allocationlistfields")

public class AllocationListFieldsController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(AllocationListFieldsController.class);
    @Autowired
    private IAllocationListFieldsService allocationListFieldsService;
    @Autowired
    public IOrgQueryService orgQueryService;


    @PostMapping("/update")
    
    public Result<?> update(@RequestBody AllocationList allocationList, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = allocationListFieldsService.checkParam(allocationList);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return allocationListFieldsService.update(allocationList,user.getId());
        } catch (Exception e) {
            logger.error("insert  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    /**
     * 查询列表自定义配置列表
     *
     * @return
     */
    @PostMapping("/getAllocationListFieldsByKey")
    
    public Result<?> getAllocationListFieldsByKey(@RequestBody QueryAllocationList queryAllocationList, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isBlank(queryAllocationList.getKey())){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("allocationlistfields.keyIsEmpty"));
            }
            AllocationListVo allocationListVo = allocationListFieldsService.getAllocationListFieldsByKey(queryAllocationList.getKey(),user.getId());
            return new Result<>(MessageEnum.SUCCESS, allocationListVo);
        } catch (Exception e) {
            logger.error("Query task strategy List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


}
