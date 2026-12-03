package com.wdkj.plugs.devicediscover.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.service.impl.OrgQueryServiceImpl;
import com.wdkj.plugs.devicediscover.dao.DeviceDiscoveryRuleDao;
import com.wdkj.plugs.devicediscover.service.DeviceDiscoveryRuleService;
import com.wdkj.plugs.devicediscover.util.IpUtil;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.DeviceDiscoveryRule;
import com.wdkj.plugs.model.bo.DeviceDiscoveryRuleAction;
import com.wdkj.plugs.model.bo.DeviceDiscoveryRuleCondition;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.to.DeviceDiscoveryRuleResult;
import com.wdkj.plugs.model.vo.DeviceDiscoveryRuleActionVO;
import com.wdkj.plugs.model.vo.DeviceDiscoveryRuleQuery;
import com.wdkj.plugs.model.vo.DeviceDiscoveryRuleVO;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @description:
 * @author: guoyang
 * @date: 2023/3/7
 **/
@Service
public class DeviceDiscoveryRuleServiceImpl implements DeviceDiscoveryRuleService {
    @Resource
    private LocaleMessage localeMessage;

    @Resource
    DeviceDiscoveryRuleDao deviceDiscoveryRuleDao;
    @Resource
    OrgQueryServiceImpl orgQueryService;
    @Resource
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @Override
    public PageList<DeviceDiscoveryRuleResult> getPageList(DeviceDiscoveryRuleQuery deviceDiscoveryRuleQuery) {
        PageBounds pageBounds = new PageBounds(deviceDiscoveryRuleQuery.getPageNo(), deviceDiscoveryRuleQuery.getPageSize());
        PageList<DeviceDiscoveryRuleResult> deviceDiscoveryRuleResults = deviceDiscoveryRuleDao.getPage(deviceDiscoveryRuleQuery, pageBounds);
        deviceDiscoveryRuleResults.stream().forEach(result -> {
            Org orgById = orgQueryService.findOrgById(result.getOrgId());
            if (Objects.nonNull(orgById)) {
                result.setOrgName(orgById.getOrgName());
            }
            result.setGetherLabelName(result.toLabelName());

        });

        return deviceDiscoveryRuleResults;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> add(DeviceDiscoveryRuleVO deviceDiscoveryRuleVO) throws ServiceException {
        checkParam(deviceDiscoveryRuleVO);
        DeviceDiscoveryRule deviceDiscoveryRule = DeviceDiscoveryRuleVO.voToBo(deviceDiscoveryRuleVO);
//        保存发现规则
        deviceDiscoveryRule.setIsExcute(1);
        deviceDiscoveryRule.setStatus(0);
        deviceDiscoveryRule.setDelFlag(0);
        deviceDiscoveryRuleDao.add(deviceDiscoveryRule);
        saveConditionAndAction(deviceDiscoveryRuleVO, deviceDiscoveryRule);
        return new Result<>(MessageEnum.SUCCESS_ADD, new LogContent(deviceDiscoveryRuleVO.getName()), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 保存条件和动作
     *
     * @param deviceDiscoveryRuleVO
     * @param deviceDiscoveryRule
     */
    @Transactional(rollbackFor = Exception.class)
    private void saveConditionAndAction(DeviceDiscoveryRuleVO deviceDiscoveryRuleVO, DeviceDiscoveryRule deviceDiscoveryRule) {
        if (deviceDiscoveryRule.getActionConfig() == 0) {
            //        保存条件
            if (deviceDiscoveryRuleVO.getConditionsList().size() > 0) {
                List<DeviceDiscoveryRuleCondition> conditionsList = deviceDiscoveryRuleVO.getConditionsList();
                for (DeviceDiscoveryRuleCondition condition : conditionsList) {
                    condition.setRuleId(deviceDiscoveryRule.getId());
                }
                deviceDiscoveryRuleDao.addCondtions(deviceDiscoveryRuleVO.getConditionsList());
            }
//        保存动作
            DeviceDiscoveryRuleAction deviceDiscoveryRuleAction = DeviceDiscoveryRuleActionVO.voToBo(deviceDiscoveryRuleVO.getAction());
            deviceDiscoveryRuleAction.setRuleId(deviceDiscoveryRule.getId());
            deviceDiscoveryRuleDao.addAction(deviceDiscoveryRuleAction);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> update(DeviceDiscoveryRuleVO deviceDiscoveryRuleVO) throws ServiceException {
        checkParam(deviceDiscoveryRuleVO);
        DeviceDiscoveryRule deviceDiscoveryRule = DeviceDiscoveryRuleVO.voToBo(deviceDiscoveryRuleVO);
//        保存发现规则  需要立即执行一次
        deviceDiscoveryRule.setIsExcute(1);
        deviceDiscoveryRuleDao.updateSelective(deviceDiscoveryRule);
//        保存之前把之前的条件,动作 删除了
        deviceDiscoveryRuleDao.deleteConditionByRuleId(deviceDiscoveryRule.getId());
        deviceDiscoveryRuleDao.deleteActionByRuleId(deviceDiscoveryRule.getId());
        saveConditionAndAction(deviceDiscoveryRuleVO, deviceDiscoveryRule);
        return new Result<>(MessageEnum.SUCCESS_UPDATE, new LogContent(deviceDiscoveryRuleVO.getName()), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public DeviceDiscoveryRuleVO getById(Integer id) {
        DeviceDiscoveryRule deviceDiscoveryRule = deviceDiscoveryRuleDao.getById(id);
        DeviceDiscoveryRuleVO deviceDiscoveryRuleVO = new DeviceDiscoveryRuleVO(deviceDiscoveryRule);
        Org org = orgQueryService.findOrgById(deviceDiscoveryRuleVO.getOrgId());
        deviceDiscoveryRuleVO.setOrgName(org.getOrgName());
        SysGether getherByCode = deviceDiscoveryRuleDao.getGetherByCode(deviceDiscoveryRule.getGetherCode(), 2);
        deviceDiscoveryRuleVO.setGetherName(getherByCode.getName());
        deviceDiscoveryRuleVO.setGetherLabelName(getherByCode.toLabelName());
//       查询相应的动作 和 条件
        DeviceDiscoveryRuleAction action = deviceDiscoveryRuleDao.getActionByRuleId(id);
        List<DeviceDiscoveryRuleCondition> conditions = deviceDiscoveryRuleDao.getConditionByRuleId(id);
        if (deviceDiscoveryRule.getActionConfig() == 0) {
            DeviceDiscoveryRuleActionVO deviceDiscoveryRuleActionVO = new DeviceDiscoveryRuleActionVO(action);
            deviceDiscoveryRuleVO.setAction(deviceDiscoveryRuleActionVO);
            deviceDiscoveryRuleVO.setConditionsList(conditions);
        }
        return deviceDiscoveryRuleVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> updateStatus(List<Integer> ids, Integer status) throws ServiceException {
//        校验传入的id是否存在
        List<DeviceDiscoveryRule> deviceDiscoveryRules = deviceDiscoveryRuleDao.getListById(ids, 0);
//        如果通过传入id查询得到的结果跟实际不符合 说明 id不存在
        if (deviceDiscoveryRules.size() != ids.size()) {
            throw new ServiceException(localeMessage.getMessage("backup.PETCI"));
        }
        deviceDiscoveryRuleDao.updateStatus(ids, status);
        String names = sysAuditLogQueryService.queryNameByIdsList("device_discovery_rule", "name", "id", ids);
        return new Result<>(MessageEnum.SUCCESS_ACTION, new LogContent(names), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> delete(List<Integer> ids) throws ServiceException {
        List<DeviceDiscoveryRule> deviceDiscoveryRules = deviceDiscoveryRuleDao.getListById(ids, 0);
        if (deviceDiscoveryRules.size() != ids.size()) {
            throw new ServiceException(localeMessage.getMessage("backup.PETCI"));
        }
        deviceDiscoveryRuleDao.deleteRuleById(ids);
//        删除对应的动作 条件
        for (Integer id : ids) {
            deviceDiscoveryRuleDao.deleteActionByRuleId(id);
            deviceDiscoveryRuleDao.deleteConditionByRuleId(id);
        }
//        对应的发现数据删除
        deviceDiscoveryRuleDao.deleteDiscoveryDataByRuleId(ids);
        String names = sysAuditLogQueryService.queryNameByIdsList("device_discovery_rule", "name", "id", ids);
        return new Result<>(MessageEnum.SUCCESS_DETELE, new LogContent(names), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 获取动作配置的指标
     *
     * @return
     */
    @Override
    public Result<?> getDict(String type) {
        List<JSONObject> targets = deviceDiscoveryRuleDao.getDict(type);
        for (JSONObject target : targets) {
            target.put("value", target.getInteger("value"));
        }
        return new Result<>(MessageEnum.SUCCESS, targets);
    }

    /**
     * 校验参数是否合规
     *
     * @param deviceDiscoveryRuleVO
     */
    private void checkParam(DeviceDiscoveryRuleVO deviceDiscoveryRuleVO) throws ServiceException {
//        检查名字是否重复
        List<DeviceDiscoveryRule> rules = deviceDiscoveryRuleDao.getByRuleName(deviceDiscoveryRuleVO.getName());
        if (rules.size() != 0) {
            for (DeviceDiscoveryRule rule : rules) {
                if (!rule.getId().equals(deviceDiscoveryRuleVO.getId())) {
                    throw new ServiceException(localeMessage.getMessage("deviceDiscover.RNAE"));
                }
            }
        }
        //        组织
        Org orgById = orgQueryService.findOrgById(deviceDiscoveryRuleVO.getOrgId());
        if (Objects.isNull(orgById)) {
            throw new ServiceException(localeMessage.getMessage("deviceDiscover.PETCOI"));
        }
//        采集器
        SysGether gether = deviceDiscoveryRuleDao.getGetherByCode(deviceDiscoveryRuleVO.getGetherCode(), 2);
        if (Objects.isNull(gether)) {
            throw new ServiceException(localeMessage.getMessage("deviceDiscover.PETCCC"));
        }
//      校验起始ip
        checkStartEndIp(deviceDiscoveryRuleVO.getStartIp(), deviceDiscoveryRuleVO.getEndIp());
//        相同的采集器 的  发现ip不能有交叉
        checkIPCross(deviceDiscoveryRuleVO.getStartIp(), deviceDiscoveryRuleVO.getEndIp(), deviceDiscoveryRuleVO.getGetherCode(), deviceDiscoveryRuleVO.getId());
//       校验条件和动作
        if (deviceDiscoveryRuleVO.getActionConfig() == 0) {
            //        动作
            checkAction(deviceDiscoveryRuleVO.getAction());
//       条件
            checkCondition(deviceDiscoveryRuleVO.getConditionsList());
        }
    }

    /**
     * 相同的采集器 的  发现ip不能有交叉
     *
     * @param startIp
     * @param endIp
     * @param code
     */
    private void checkIPCross(String startIp, String endIp, String code, Integer ruleId) throws ServiceException {
        List<DeviceDiscoveryRule> rules = deviceDiscoveryRuleDao.getListbyGetherCode(code);
        String ip1 = startIp + "-" + endIp;
        for (DeviceDiscoveryRule rule : rules) {
            if (ruleId != null && rule.getId().equals(ruleId)) {
                continue;
            }
            String ip2 = rule.getStartIp() + "-" + rule.getEndIp();
            if (IpUtil.ipRange1IntersectIpRange2(ip1, ip2)) {
                throw new ServiceException(localeMessage.getMessage("deviceDiscover.TISOWTISOER"));
            }
            ;

        }
    }

    /**
     * 校验规则中的条件
     *
     * @param conditionsList
     */
    private void checkCondition(List<DeviceDiscoveryRuleCondition> conditionsList) throws ServiceException {
        for (DeviceDiscoveryRuleCondition condition : conditionsList) {
            Integer standard = condition.getStandard();
        }

    }

    /**
     * 校验规则中的条件 是否符合要求
     *
     * @param action
     */
    private void checkAction(DeviceDiscoveryRuleActionVO action) throws ServiceException {
//        校验分组id
        List<Integer> groupIds = action.getGroupIds();
        if (Objects.nonNull(groupIds) && groupIds.size() != 0) {
            List<Group> groups = deviceDiscoveryRuleDao.getGroupInfoById(groupIds, 0);
            if (groupIds.size() != groups.size()) {
                throw new ServiceException(localeMessage.getMessage("deviceDiscover.PETCG"));
            }
        }
//        校验探针ip
        List<String> probeIds = action.getProbeIds();
        if (Objects.nonNull(probeIds)) {
            for (String probeCode : probeIds) {
                SysGether getherByCode = deviceDiscoveryRuleDao.getGetherByCode(probeCode, 1);
                if (Objects.isNull(getherByCode)) {
                    throw new ServiceException(localeMessage.getMessage("deviceDiscover.PETCDTPN"));
                }
            }
        }
//        校验指标  当动作类型等于“创建采集任务”时 才需要判断指标
        if (action.getActionType() == 1) {
            List<Integer> deviceTargets = action.getDeviceTarget();
            if (Objects.isNull(deviceTargets)) {
                throw new ServiceException(localeMessage.getMessage("deviceDiscover.PETI"));
            } else {
                Result<List<JSONObject>> deviceDiscoveryTarget = (Result<List<JSONObject>>) getDict("device_discovery_target");
                List<JSONObject> data = (List<JSONObject>) deviceDiscoveryTarget.getData();
                List<Integer> targetIds = data.stream().map(jsonObject -> {
                    return jsonObject.getInteger("value");
                }).collect(Collectors.toList());
                for (Integer de : deviceTargets) {
                    if (!targetIds.contains(de)) {
                        throw new ServiceException(localeMessage.getMessage("deviceDiscover.PETCI"));
                    }
                }
            }
        } else {
            action.setDeviceTarget(new ArrayList<>());
        }
    }

    /**
     * 校验起始ip是否符合规范
     *
     * @param startIp
     * @param endIp
     * @throws ServiceException
     */
    private void checkStartEndIp(String startIp, String endIp) throws ServiceException {
        String separation = ".";
        boolean ipv6State = false;
        if (IpVerify.verifyIPv6(startIp)) {
            separation = ":";
            ipv6State = true;
        }
        int startLastPoint = startIp.lastIndexOf(separation);
        String prefixStart = startIp.substring(0, startLastPoint);
        int endLastPoint = endIp.lastIndexOf(separation);
        String prefixEnd = startIp.substring(0, endLastPoint);
        if (!prefixStart.equals(prefixEnd)) {
            throw new ServiceException(localeMessage.getMessage("deviceDiscover.TFTDOTSIMBCWTSI"));
        }
        Integer startIpSuffix = 0;
        Integer endIpSuffix = 0;
        if (ipv6State) {
            // 转成全写进行比较
            String startIpStr = IpVerify.getFullIPv6(startIp);
            String endIpStr = IpVerify.getFullIPv6(endIp);

            startLastPoint = startIpStr.lastIndexOf(separation);
            endLastPoint = endIpStr.lastIndexOf(separation);

            startIpSuffix = Integer.parseInt(startIpStr.substring(startLastPoint + 1), 16);
            endIpSuffix = Integer.parseInt(endIpStr.substring(endLastPoint + 1), 16);
        } else {
            startIpSuffix = Integer.valueOf(startIp.substring(startLastPoint + 1));
            endIpSuffix = Integer.valueOf(endIp.substring(endLastPoint + 1));
        }
        if (startIpSuffix >= endIpSuffix) {
            throw new ServiceException(localeMessage.getMessage("deviceDiscover.TFDOTSINTBGTTFDOTSI"));
        }
    }
}
