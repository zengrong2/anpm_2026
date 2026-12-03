package com.wdkj.plugs.devicediscover.web;

import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.devicediscover.service.IDeviceDetailService;
import com.wdkj.plugs.model.bo.FlowQuery;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.InterfaceDataTable;
import com.wdkj.plugs.model.vo.SnmpDevPortVo;
import com.wdkj.plugs.utils.enu.MessageEnum;



import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_62;

/**
 * @class: DeviceModelController
 * @description: 设备详情
 * @author: penglei
 * @create: 2023-03-24
 **/

@RestController
@RequestMapping("/deviceDetail")
public class DeviceDetailController extends MController {

    @Autowired
    private HttpServletRequest request;

    @Autowired
    private IDeviceDetailService service;
    @Resource
    private IOrgQueryService orgQueryService;


    
    @PostMapping("/queryInterfaceByDeviceId")
    public Result<?> queryInterfaceByDeviceId(@RequestParam Integer deviceId,
                                              @RequestParam(required = false, defaultValue = "0") Integer queryManualAddition,
                                              HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        List<DevPort> list = service.queryInterfaceByDeviceId(deviceId, queryManualAddition, orgIds);
        return new Result<>(MessageEnum.SUCCESS, list);
    }


    
    @PostMapping("/networkNeighbor")
    public Result<?> networkNeighbor(@RequestBody String param) {

//        User user = Context.getCurrentUser(request);
//        if (user == null) {
//            return new Result<>(MessageEnum.LOGIN_NO);
//        }
        JSONObject json = JSONObject.parseObject(param);
        Integer pageNo = json.getInteger("pageNo");
        Integer pageSize = json.getInteger("pageSize");
        Integer devId = json.getInteger("devId");
        Map<String, Object> map = new HashMap<>(12);
        map.put("devId", devId);
        PageList<Map<String, Object>> list = service.networkNeighbor(map, pageNo, pageSize);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));

    }

    
    @PostMapping("/queryArp")
    public Result<?> queryArp(@RequestBody String param) {

//        User user = Context.getCurrentUser(request);
//        if (user == null) {
//            return new Result<>(MessageEnum.LOGIN_NO);
//        }
        JSONObject json = JSONObject.parseObject(param);
        Integer pageNo = json.getInteger("pageNo");
        Integer pageSize = json.getInteger("pageSize");
        Integer devPortId = json.getInteger("devPortId");
        Integer devId = json.getInteger("devId");
        String startTime = json.getString("startTime");
        String endTime = json.getString("endTime");
        Map<String, Object> map = new HashMap<>(12);
        map.put("devId", devId);
        map.put("devPortId", devPortId);
        map.put("startTime", startTime);
        map.put("endTime", endTime);
        PageList<Map<String, Object>> list = service.queryArp(map, pageNo, pageSize);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));

    }

    
    @PostMapping("/queryMac")
    public Result<?> queryMac(@RequestBody String param) {

//        User user = Context.getCurrentUser(request);
//        if (user == null) {
//            return new Result<>(MessageEnum.LOGIN_NO);
//        }
        JSONObject json = JSONObject.parseObject(param);
        Integer pageNo = json.getInteger("pageNo");
        Integer pageSize = json.getInteger("pageSize");
        Integer devPortId = json.getInteger("devPortId");
        Integer devId = json.getInteger("devId");
        String startTime = json.getString("startTime");
        String endTime = json.getString("endTime");
        Map<String, Object> map = new HashMap<>(12);
        map.put("devId", devId);
        map.put("devPortId", devPortId);
        map.put("startTime", startTime);
        map.put("endTime", endTime);
        PageList<Map<String, Object>> list = service.queryMac(map, pageNo, pageSize);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));

    }


    /***
     * 查询接口下拉列表
     */
    @GetMapping("/queryInterfaceInfoSelect")
    public Result<?> queryInterfaceInfoSelect() {
        Map<String, List<InterfaceDataTable>> list = service.queryInterfaceInfoSelect();
        return new Result<>(MessageEnum.SUCCESS, list);
    }

    /***
     * 保存接口下拉列表
     */
    @PostMapping("/saveInterfaceRemarks")
    public Result<?> saveInterfaceRemarks(@RequestBody String param) {
        JSONObject json = JSONObject.parseObject(param);
        String portId = StringUtils.defaultIfBlank(json.getString("portId"), "");
        String remarks = StringUtils.defaultIfBlank(json.getString("remarks"), "");
        if(StringUtils.isBlank(portId)){
            return new Result(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
        }
        DevPort devPort= new DevPort();
        devPort.setId(Integer.valueOf(portId));
        devPort.setRemarks(remarks);
        service.saveInterfaceRemarks(devPort);
        return new Result<>(MessageEnum.SUCCESS);
    }


    
    @PostMapping("/queryInterfaceInfo")
    public Result<?> queryInterfaceInfo(@RequestBody String param) {

        JSONObject json = JSONObject.parseObject(param);
        Integer pageNo = json.getInteger("pageNo");
        Integer pageSize = json.getInteger("pageSize");
        Integer devId = json.getInteger("devId");
        String fieldName = StringUtils.defaultIfBlank(json.getString("fieldName"), "");
        String orderBy = StringUtils.defaultIfBlank(json.getString("orderBy"), "");
        Map<String, Object> map = new HashMap<>(12);
        map.put("devId", devId);
        map.put("fieldName", fieldName);
        map.put("orderBy", orderBy);
        map.put("keyWords", StringUtils.defaultIfBlank(json.getString("keyWords"), ""));
        map.put("runStatus", StringUtils.defaultIfBlank(json.getString("runStatus"), ""));
        map.put("manageStatus", StringUtils.defaultIfBlank(json.getString("manageStatus"), ""));
        map.put("duplexStatus", StringUtils.defaultIfBlank(json.getString("duplexStatus"), ""));
        map.put("ifType", StringUtils.defaultIfBlank(json.getString("ifType"), ""));
        PageList<SnmpDevPortVo> list = service.queryInterfaceInfo(map, pageNo, pageSize);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));

    }

    
    @PostMapping("/querySnmpFlow")
    public Result<?> querySnmpFlow(@RequestBody FlowQuery flowQuery) {

        LocalDateTime beginTime = flowQuery.getStartTime();
        LocalDateTime endTime = flowQuery.getEndTime();
        if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
            return new Result(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
        }
        Map<String, Object> result = service.querySnmpFlow(flowQuery);
        return new Result<>(MessageEnum.SUCCESS, result);
    }

    @PostMapping("/updateFlowCongestionAlarm")
    
    
    public Result<?> updateFlowCongestionAlarm(HttpServletRequest request, Integer portId, Integer flowCongestionAlarm) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        Result result = new Result();
        try {
            return service.updateFlowCongestionAlarm(portId, flowCongestionAlarm);
        } catch (Exception e) {
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(e.getMessage());
            e.printStackTrace();
        }
        return result;
    }

    @PostMapping("/getFlowCongestionAlarmByPortId")
    
    
    public Result<Void> getFlowCongestionAlarmByPortId(Integer portId) {
        try {
            User user = Context.getCurrentUser(request);
            if (Objects.isNull(user)) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Map<String, Object> map = service.getFlowCongestionAlarmByPortId(portId);
            return new Result(MessageEnum.SUCCESS.code(), map);
        } catch (Exception e) {
            return new Result(MessageEnum.FAIL);
        }
    }
}
