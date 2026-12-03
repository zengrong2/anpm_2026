package com.wdkj.plugs.sysgether.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.bo.SysGetherQuery;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.vo.VSysGetherCountVo;
import com.wdkj.plugs.model.vo.VSysGetherVo;
import com.wdkj.plugs.sysgether.dao.ISysGetherDao;
import com.wdkj.plugs.sysgether.service.ISysGetherService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.ip.IPCheckUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * description:snmp采集器管理
 * author: liupan
 * date: 2021-04.8.28:17
 **/

@Service
@Transactional(rollbackFor = Exception.class)
public class SysGetherServiceImpl implements ISysGetherService {
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private ISysGetherDao sysGetherMapper;


    @Resource
    private IOrgQueryService orgQueryService;
    private final static Integer SNMP_TYPE = 2;
    private final static Integer PROBE_TYPE = 1;

    @Override
    public PageList<VSysGetherVo> list(User user, SysGetherQuery sysGetherQuery, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        if (StringUtils.isNotBlank(sysGetherQuery.getStatus())) {
            sysGetherQuery.setQueryState(Integer.valueOf(sysGetherQuery.getStatus()));
        }
        PageList<VSysGetherVo> pageList = sysGetherMapper.queryByPage(null, sysGetherQuery, pageBounds);
        List<String> type1Code = pageList.stream().filter(it -> it.getType() == 1).map(VSysGetherVo::getCode).collect(Collectors.toList());
        List<Integer> otherTypeId = pageList.stream().filter(it -> it.getType() != 1).map(VSysGetherVo::getId).collect(Collectors.toList());
        List<VSysGetherCountVo> dialCountList = new ArrayList<>();
        List<VSysGetherCountVo> snmpCountList = new ArrayList<>();
        List<VSysGetherCountVo> rpingCountList = new ArrayList<>();
        if (!type1Code.isEmpty()) {
            dialCountList = sysGetherMapper.getDialCount(type1Code);
        }
        if (!otherTypeId.isEmpty()) {
            snmpCountList = sysGetherMapper.getSnmpCount(otherTypeId);
            rpingCountList = sysGetherMapper.getRpingCount(otherTypeId);

        }

        List<Org> orgs = orgQueryService.queryAllOrg();
        if (CollectionUtils.isEmpty(orgs)) {
            orgs = new ArrayList<>(1);
        }

        for (VSysGetherVo vo : pageList) {

            // 替换用户输入的值
            vo.copyAttribute();
            // 处理授权机构
            String authorizedOrgIds = vo.getAuthorizedOrgIds();
            if (StringUtils.isNotBlank(authorizedOrgIds)) {
                List<Integer> ordIds = ListUtils.StringToList(authorizedOrgIds);
                vo.setAuthorizedOrgNames(orgs.stream().filter(org -> {
                    return ordIds.contains(org.getId());
                }).map(Org::getOrgName).collect(Collectors.joining(",")));
            }
            // snmp 采集器
            if (vo.getType() == StatusEnum.STATUS2.code()) {
                // 默认为空，就为 离线状态
                if (Objects.isNull(vo.getSflowStatus())) {
                    vo.setSflowStatus(StatusEnum.STATUS2.code());
                }
                // 处理活跃时间（lastActiveTs，SflowLastActiveTs 那个时间大，就取那个）
                Integer lastActiveTsLong = vo.getLastActiveTsLong();
                if (Objects.isNull(lastActiveTsLong)) {
                    lastActiveTsLong = 0;
                }
                Integer sflowLastActiveTsLong = vo.getSflowLastActiveTsLong();
                if (Objects.isNull(sflowLastActiveTsLong)) {
                    sflowLastActiveTsLong = 0;
                }
                if (sflowLastActiveTsLong > lastActiveTsLong) {
                    vo.setLastActiveTs(vo.getSflowLastActiveTs());
                }
                // 处理状态
                if (vo.getStatus() == StatusEnum.STATUS1.code() && vo.getSflowStatus() == StatusEnum.STATUS1.code()) {
                    vo.setStatusName(MessageEnum.NORMAL.lable());
                    vo.setStatus(StatusEnum.STATUS1.code());
                } else {
                    List<String> errorMsg = new ArrayList<>(2);
                    if (vo.getStatus() == StatusEnum.STATUS2.code() && vo.getSflowStatus() == StatusEnum.STATUS2.code()) {
                        errorMsg.add(localeMessage.getMessage("snmpGether.offLine"));
                    } else {
                        if (vo.getStatus() == StatusEnum.STATUS2.code()) {
                            // 采集器离线
                            errorMsg.add(localeMessage.getMessage("snmpGether.off_line"));
                        }
                        if (vo.getSflowStatus() == StatusEnum.STATUS2.code()) {
                            // 流量采集离线
                            errorMsg.add(localeMessage.getMessage("flowGether.off_line"));
                        }
                    }
                    // 最后赋值
                    vo.setStatusName(MessageEnum.OFF_LINE.lable());
                    vo.setStatus(StatusEnum.STATUS2.code());
                    vo.setStatusErrorMsg(StringUtils.join(errorMsg, ";"));
                }
            } else {
                if (vo.getStatus() == StatusEnum.STATUS1.code()) {
                    vo.setStatusName(MessageEnum.NORMAL.lable());
                } else {
                    vo.setStatusName(MessageEnum.OFF_LINE.lable());
                }
            }

            vo.setLabelName(vo.toLabelName());
            if (vo.getType() == 1) {
                vo.setTaskNum(dialCountList.stream().filter(it -> it.getGetherCode().equals(vo.getCode()) && it.getStartState() == 1).mapToInt(VSysGetherCountVo::getCount).sum());
                vo.setTaskTotalNum(dialCountList.stream().filter(it -> it.getGetherCode().equals(vo.getCode())).mapToInt(VSysGetherCountVo::getCount).sum());
            } else {
                //计算任务数 snmp+rping
                int sum = snmpCountList.stream().filter(it -> it.getGetherId().equals(vo.getId()) && it.getStatus() == 0).mapToInt(VSysGetherCountVo::getCount).sum();
                int rping = rpingCountList.stream().filter(it -> it.getGetherId().equals(vo.getId()) && it.getStatus() == 1).mapToInt(VSysGetherCountVo::getCount).sum();
                int sumAll =snmpCountList.stream().filter(it -> it.getGetherId().equals(vo.getId())).mapToInt(VSysGetherCountVo::getCount).sum();
                int rpingAll =rpingCountList.stream().filter(it -> it.getGetherId().equals(vo.getId())).mapToInt(VSysGetherCountVo::getCount).sum();

                vo.setTaskNum( sum+ rping);
                vo.setTaskTotalNum(sumAll+rpingAll);
            }
        }
        return pageList;
    }

    @Override
    public Result<?> validationParam(SysGether sysGether) {
        if (sysGether.getIp() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.COLLECTOR_IP_NULL.lable());
        }
        //验证采集器ip
        if (!IPCheckUtil.isCorrectIp(sysGether.getIp())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("sysgether.TCIFII"));
        }
        if (sysGether.getName() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NAME_NOT_NULL.lable());
        }
        // ipv6 简写模式
        sysGether.setIp(IpVerify.getShortIPv6(sysGether.getIp()));

        //验证采集器名称
        String name = CheckParamsUtils.checkString(sysGether.getName(), localeMessage.getMessage("sysgether.CollectorName"), 64);
        if (StringUtils.isNotEmpty(name)) {
            return new Result<>(MessageEnum.FAIL, name);
        }
        if (sysGether.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.ORGID_NOT_NULL.lable());
        }

        // 判断采集器的授权机构
        if (StringUtils.isBlank(sysGether.getAuthorizedOrgIds())) {
            return new Result<>(MessageEnum.FAIL, EnumTypeHandleUtils.getMessage("sysgether.authorizedorg.not.empty"));
        }
        /*else {
            List<String> list = ListUtils.StringToListStr(sysGether.getAuthorizedOrgIds());
            if (list.size() > BaseConstant.FIGURE_50) {
                return new Result<>(MessageEnum.FAIL, EnumTypeHandleUtils.getMessage("sysgether.authorizedorg.max50Error"));
            }
        }*/
        //验证机构
        String orgId = CheckParamsUtils.checkInteger(sysGether.getOrgId(), localeMessage.getMessage("sysgether.InstitutionId"));
        if (StringUtils.isNotEmpty(orgId)) {
            return new Result<>(MessageEnum.FAIL, orgId);
        }
        if (sysGether.getType() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.TYPE_IS_NULL.lable());
        }
        //验证采集器类型
        String type = CheckParamsUtils.checkInteger(sysGether.getType(), localeMessage.getMessage("sysgether.CollectorType"));
        if (StringUtils.isNotEmpty(type)) {
            return new Result<>(MessageEnum.FAIL, type);
        }
        //验证描述
        String remarks = CheckParamsUtils.checkString1(sysGether.getRemarks(), localeMessage.getMessage("group.describe"), 200);
        if (StringUtils.isNotEmpty(remarks)) {
            return new Result<>(MessageEnum.FAIL, remarks);
        }
        //验证名称不能重复
        Integer nameNum = sysGetherMapper.getCountByName(sysGether.getName(), sysGether.getType(), sysGether.getId(), sysGether.getOrgId());
        if (nameNum > 0) {
            return new Result<>(MessageEnum.NAME_REPEAT, MessageEnum.NAME_REPEAT.lable());
        }
        //验证ip不能重复
        Integer num = sysGetherMapper.getCountByIp(sysGether.getIp(), sysGether.getType(), sysGether.getId(), sysGether.getOrgId());
        if (num > 0) {
            return new Result<>(MessageEnum.COLLECTOR_IP_REPEAT, MessageEnum.COLLECTOR_IP_REPEAT.lable());
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public SysGether save(SysGether sysGether) {
        Date date = new Date();
        sysGether.setCode(String.valueOf(date.getTime()));
        sysGether.setCreateTime(new Date());
        sysGether.setStatus(StatusEnum.STATUS2.code());
        sysGether.setSflowStatus(StatusEnum.STATUS2.code());
        sysGetherMapper.insertSelective(sysGether);
        SysGether item = sysGetherMapper.selectByPrimaryKey(sysGether.getId());
        return item;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public SysGether update(SysGether sysGether, SysGether bean) {
        if (bean.getType().equals(PROBE_TYPE) && !sysGether.getIp().equals(bean.getIp())) {
            sysGetherMapper.updateSysDialConfigSourceIp(sysGether.getIp(), sysGether.getShowIp(), bean.getIp());
        }
        //如果修改了组织，则对应采集器的任务的组织机构也要修改
        if (!Objects.equals(sysGether.getOrgId(), bean.getOrgId())) {
            //snmp采集器
            if (Objects.equals(bean.getType(), SNMP_TYPE))
            {
                //修改snmp任务orgId
                sysGetherMapper.updateSnmpDevOrgIdByGatherId(sysGether.getOrgId(), bean.getId());
                //修改snmpRepeat的orgId
                sysGetherMapper.updateSnmpRepeatOrgIdByGatherId(sysGether.getOrgId(), bean.getId());
            }
        }
        sysGetherMapper.updateByPrimaryKeySelective(sysGether);
        SysGether item = sysGetherMapper.selectByPrimaryKey(sysGether.getId());
        return item;
    }

    @Override
    public SysGether getById(Integer id) {
        return sysGetherMapper.selectByPrimaryKey(id);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void delete(String ids) {
        List<Integer> idList = ListUtils.StringToList(ids);
        if (CollectionUtils.isEmpty(idList)) {
            return;
        }
        sysGetherMapper.deleteByIds(idList);

        // 删除告警信息
        sysGetherMapper.deleteAlarmByIds(idList);
        sysGetherMapper.deleteAlarmDeriveByIds(idList);
        sysGetherMapper.deleteAlarmHistoryByIds(idList);
        sysGetherMapper.deleteAlarmHistoryDeriveByIds(idList);
    }

    @Override
    public List<VSysGetherVo> getList(List<Integer> orgIds, Integer type) {

        return sysGetherMapper.getList(orgIds, type);
    }

    @Override
    public List<VSysGetherVo> getAuthorizedOrgList(Integer orgId, Integer type) {
        return sysGetherMapper.getAuthorizedOrgList(orgId, type);
    }

    @Override
    public Result<?> isHasTask(String ids) {
        String[] array = ids.split(",");
        for (String id : array) {
            SysGether gether = sysGetherMapper.selectByPrimaryKey(Integer.parseInt(id));
            if (gether == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.DATA_IS_DELETE.lable());
            }
            Integer taskNum = 0;
            if (gether.getType() == 1) {//C探针
                taskNum = sysGetherMapper.getCountSysConfigBySourceIp(gether.getCode());
            } else if (gether.getType() == 2) {//snmp采集器
                taskNum = sysGetherMapper.getSnmpTaskByGetherId(gether.getId());
            }
            if (taskNum > 0) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.GETHER_HAS_TASK.lable());
            }
            //采集器类型时采集器代理时检查是否有关联的设备，有设备不能删除
            if (2 == gether.getType() && StringUtils.isNotBlank(gether.getCode())) {
                Integer deviceNum = sysGetherMapper.getDeviceNumByGetherCode(gether.getCode());
                if (deviceNum > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("collectorAgent.associated.devices"));
                }
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    public List<Integer> getDepartmentOrgIdsByParentId(Integer parentId) {
        return sysGetherMapper.getDepartmentOrgIdsByParentId(parentId);
    }

    @Override
    public Integer getDataByCode(String code) {

        return sysGetherMapper.getDataByCode(code);
    }


}
