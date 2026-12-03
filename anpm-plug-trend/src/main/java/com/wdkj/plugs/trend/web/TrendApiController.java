package com.wdkj.plugs.trend.web;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.model.bo.device.*;
import com.wdkj.plugs.model.po.InterfaceManager;
import com.wdkj.plugs.model.po.SpecialDataOperatorCache;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSpecialDataIpVo;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.trend.service.TrendServiceApi;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;

/***
 * 趋势图查询管理
 * @author zxq(956607644 @ qq.com)
 * @date 2023/4/11 17:37
 */
@RestController
@RequestMapping("/trend/api")

public class TrendApiController {

    private static Logger log = LoggerFactory.getLogger(TrendApiController.class);

    @Resource
    private TrendServiceApi trendServiceApi;


    @PostMapping("/getDeviceName")
    public Result<List<NodeIpDeviceName>> getDeviceName(@RequestBody NodeIpDeviceNameQuery query) {
        try {
            NodeIpDeviceName nodeIpDeviceName = trendServiceApi.getDeviceName(query);
            return new Result<>(MessageEnum.SUCCESS, Lists.newArrayList(nodeIpDeviceName));
        } catch (Exception e) {
            log.error("拓扑图节点名称查询管理|| 执行报错|| 方法：getDeviceName error->", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/findDestIpDeviceName")
    public Result<Map<String, NodeIpDeviceName>> findDestIpDeviceName(@RequestBody DestIpDeviceNameQuery query) {
        try {
            Map<String, NodeIpDeviceName> nodeIpDeviceNames = trendServiceApi.findDestIpDeviceName(query);
            return new Result<>(MessageEnum.SUCCESS, nodeIpDeviceNames);
        } catch (Exception e) {
            log.error("批量查询拨测任务目标名称|| 执行报错|| 方法：findDestIpDeviceName error->", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/findTaskDestIpName")
    public Result<List<NodeIpDeviceName>> findTaskDestIpName(@RequestBody DestIpDeviceNameQuery query) {
        try {
            List<NodeIpDeviceName> nodeIpDeviceNames = trendServiceApi.findTaskDestIp();
            return new Result<>(MessageEnum.SUCCESS, nodeIpDeviceNames);
        } catch (Exception e) {
            log.error("定时批量查询拨测任务目标名称|| 执行报错|| 方法：findTaskDestIpName error->", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/findTaskDestIpNameByTaskId")
    public Result<List<NodeIpDeviceName>> findTaskDestIpNameByTaskId(@RequestBody DestIpDeviceNameQuery query) {
        try {
            List<NodeIpDeviceName> dataList = trendServiceApi.findTaskDestIpNameByTaskId(query);
            return new Result<>(MessageEnum.SUCCESS, dataList);
        } catch (Exception e) {
            log.error("批量查询拨测任务目标名称|| 执行报错|| 方法：findTaskDestIpNameByTaskId error->", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/getDeviceName2")
    public Result<List<NodeIpDeviceName>> getDeviceName2(@RequestBody NodeIpDeviceNameQuery query) {
        try {
            NodeIpDeviceName nodeIpDeviceName = trendServiceApi.getDeviceName(query);
            return new Result<>(MessageEnum.SUCCESS, Collections.singletonList(nodeIpDeviceName));
        } catch (Exception e) {
            log.error("拓扑图节点名称查询管理|| 执行报错|| 方法：getDeviceName2 error->", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/batchQueryNodeIpByDeviceName")
    public Result<List<NodeIpDeviceName>> batchQueryNodeIpByDeviceName(@RequestBody BatchNodeIpDeviceNameQuery query) {
        try {
            List<NodeIpDeviceName> nodeIpDeviceName = trendServiceApi.batchQueryNodeIpByDeviceNameTemp(query);
            return new Result<>(MessageEnum.SUCCESS, nodeIpDeviceName);
        } catch (Exception e) {
            log.error("拓扑图节点名称查询管理|| 执行报错|| 方法：batchQueryNodeIpByDeviceName error->", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }


    @PostMapping("/queryVirtualHostNode")
    public Result<List<NodeIpDeviceName>> queryVirtualHostNode(@RequestBody VirtualHostNodeQuery query) {
        try {
            List<NodeIpDeviceName> nameList = trendServiceApi.queryVirtualHostNode(query);
            return new Result<>(MessageEnum.SUCCESS, nameList);
        } catch (Exception e) {
            log.error("拓扑图节点名称查询管理|| 查询虚拟节点报错||方法：queryVirtualHostNode error->", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/batchQueryVirtualHostNode")
    public Result<Map<String, NodeIpDeviceName>> batchQueryVirtualHostNode(@RequestBody VirtualHostNodeQuery query) {
        try {
            Map<String, NodeIpDeviceName> nameMap = trendServiceApi.batchQueryVirtualHostNode(query);
            return new Result<>(MessageEnum.SUCCESS, nameMap);
        } catch (Exception e) {
            log.error("拓扑图节点名称查询管理|| 查询虚拟节点报错||方法：batchQueryVirtualHostNode error->", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /***
     *   查询专线运营商数的数据
     */
    @PostMapping("/findSpecialDataByTaskId")
    public Result<List<SpecialDataOperatorCache>> findSpecialDataByTaskId(@RequestBody SpecialDataNameQuery query) {
        try {
            List<SpecialDataOperatorCache> dataList = trendServiceApi.findSpecialDataByTaskId(query);
            return new Result<>(MessageEnum.SUCCESS, dataList);
        } catch (Exception e) {
            log.error("批量查询拨测任务目标名称|| 执行报错|| 方法：findTaskDestIpNameByTaskId error->", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/saveOrUpdateInterface")
    public Result<?> saveOrUpdateInterface(@RequestBody NodeIpDeviceNameQuery query, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }

        try {
            Integer editGenther = query.getEditGenther();
            if (Objects.nonNull(editGenther) && TypeEnum.TYPE1.code() == editGenther) {
                trendServiceApi.saveOrUpdateGetherName(query);
            } else {
                InterfaceManager interfaceManager = new InterfaceManager();
                interfaceManager.setCreatorId(1);
                interfaceManager.setCreateTime(new Date());
                interfaceManager.setOrgId(user.getOrgId());
                trendServiceApi.saveOrUpdateInterface(query, interfaceManager);
            }
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            log.error("拓扑图节点名称查询管理|| 执行报错|| 方法：saveOrUpdateInterface error->", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

}
