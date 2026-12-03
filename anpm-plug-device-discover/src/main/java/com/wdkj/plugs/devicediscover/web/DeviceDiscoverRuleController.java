package com.wdkj.plugs.devicediscover.web;

import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.impl.UserQueryServiceImpl;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.devicediscover.service.DeviceDiscoveryRuleService;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.to.DeviceDiscoveryRuleResult;
import com.wdkj.plugs.model.vo.DeviceDiscoveryRuleQuery;
import com.wdkj.plugs.model.vo.DeviceDiscoveryRuleVO;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;



import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * @description:  设备发现规则
 * @author: guoyang
 * @date: 2023/3/7
 **/
@RestController
@RequestMapping("/deviceDiscoverRule")
public class DeviceDiscoverRuleController extends MController {
    private static Logger logger = LoggerFactory.getLogger(DeviceDiscoverRuleController.class);
    @Autowired
    private DeviceDiscoveryRuleService deviceDiscoverRuleService;
    @Autowired
    public IOrgQueryService orgQueryService;

    @Autowired
    public UserQueryServiceImpl userQueryService;
    /**
     * 列表查询
     *
     * @param request
     * @return
     */
    @PostMapping("/list")
    
    public Result<?> list(@RequestBody  DeviceDiscoveryRuleQuery deviceDiscoveryRuleQuery, HttpServletRequest request) {
        try {
            User user = loginCheck(request);
            dealOrgIds(DeviceDiscoveryRuleQuery.class, deviceDiscoveryRuleQuery, user);
            PageList<DeviceDiscoveryRuleResult> list = deviceDiscoverRuleService.getPageList(deviceDiscoveryRuleQuery);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), deviceDiscoveryRuleQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("Query netRuleDiscoverQuery List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/add")
    
    public Result<?> add(@Validated  @RequestBody DeviceDiscoveryRuleVO deviceDiscoveryRuleVO, HttpServletRequest request) throws ServiceException {
        User user = loginCheck(request);
        deviceDiscoveryRuleVO.setCreatorId(user.getId());
        return deviceDiscoverRuleService.add(deviceDiscoveryRuleVO);


    }

    @PostMapping("/update")
    
    public Result<?> update(@Validated({UpdateGroups.class,ValidationOrder.class}) @RequestBody DeviceDiscoveryRuleVO deviceDiscoveryRuleVO, HttpServletRequest request) throws ServiceException {
            loginCheck(request);
            return deviceDiscoverRuleService.update(deviceDiscoveryRuleVO);
    }

    @PostMapping("/getDetail")
    
    public Result<?> getDetail(@RequestBody JSONObject param)  {
        Integer id = param.getInteger("id");
        if (Objects.isNull(id)) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
        }
        DeviceDiscoveryRuleVO byId = deviceDiscoverRuleService.getById(id);
        return new Result<>(MessageEnum.SUCCESS, byId);
    }
    @PostMapping("/disable")
    
    public Result<?> disable(@RequestBody JSONObject param) throws ServiceException {
        List<Integer> ids = (List<Integer>) param.get("ids");
        if (Objects.isNull(ids)||ids.size()==0) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
        }
        return deviceDiscoverRuleService.updateStatus(ids, 1);
    }

    @PostMapping("/enable")
    
    public Result<?> enable(@RequestBody JSONObject param) throws ServiceException {
        List<Integer> ids = (List<Integer>) param.get("ids");
        if (Objects.isNull(ids)||ids.size()==0) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
        }
        return deviceDiscoverRuleService.updateStatus(ids, 0);
    }


    @PostMapping("/delete")
    
    public Result<?> delete(@RequestBody JSONObject param) throws ServiceException {
             List<Integer> ids = (List<Integer>) param.get("ids");
            if (Objects.isNull(ids)||ids.size()==0) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            return deviceDiscoverRuleService.delete(ids);

    }

    @PostMapping("/getDeviceTargets")
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.SYS_DICT_DEVICE_QUERY)
    public Result<?> getDeviceTargets()  {
        return deviceDiscoverRuleService.getDict("device_discovery_target");

    }
    @PostMapping("/getStandards")
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.SYS_DICT_DEVICE_QUERY)
    public Result<?> getStandards() {
        return deviceDiscoverRuleService.getDict("device_discovery_standard");

    }
}
