package com.wdkj.plugs.qualityreportstrategy.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.model.bo.QualityReportStrategyConditionQuery;
import com.wdkj.plugs.model.bo.QualityReportStrategyQuery;
import com.wdkj.plugs.model.po.QualityReportStrategy;
import com.wdkj.plugs.model.po.QualityReportStrategyConditionPO;
import com.wdkj.plugs.qualityreportstrategy.dao.mysql.QualityReportStrategyConditionMapper;
import com.wdkj.plugs.qualityreportstrategy.dao.mysql.QualityReportStrategyDao;
import com.wdkj.plugs.qualityreportstrategy.service.IQualityReportStrategyService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.QualityReportStrategyConditionEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.xss.XssUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_4;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_90;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@Service
public class QualityReportStrategyServiceImpl implements IQualityReportStrategyService {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(QualityReportStrategyServiceImpl.class);

    @Autowired
    private QualityReportStrategyDao qualityReportStrategyDao;
    @Autowired
    private IOrgQueryService orgQueryService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Resource
    private QualityReportStrategyConditionMapper qualityReportStrategyConditionMapper;
    @Resource
    private IQualityReportStrategyService qualityReportStrategyService;

    @Override
    public PageList<QualityReportStrategy> getPageList(User user, QualityReportStrategyQuery qualityReportStrategyQuery, Integer pageNo, Integer pageSize) {

        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                qualityReportStrategyQuery.setOrgIds(user.getOrg().getChildrenIds());
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                qualityReportStrategyQuery.setUserId(user.getId());
            }
        }
        if (StringUtils.isNotBlank(qualityReportStrategyQuery.getKeyWord())) {
            qualityReportStrategyQuery.setKeyWord(XssUtils.clean(qualityReportStrategyQuery.getKeyWord()));
        }

        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<QualityReportStrategy> pageList = qualityReportStrategyDao.getPageList(qualityReportStrategyQuery, pageBounds);
        if (!CollectionUtils.isEmpty(pageList)) {
            // 查询条件信息数据
            QualityReportStrategyConditionQuery conditionQuery = new QualityReportStrategyConditionQuery();
            conditionQuery.setStrategyIdAll(pageList.stream().map(QualityReportStrategy::getId).collect(Collectors.toList()));
            List<QualityReportStrategyConditionPO> list = qualityReportStrategyConditionMapper.list(conditionQuery);
            if (CollectionUtils.isEmpty(list)) {
                return pageList;
            }
            // 按照策略ID分组
            Map<Integer, List<QualityReportStrategyConditionPO>> dataMap = list.stream().collect(Collectors.groupingBy(QualityReportStrategyConditionPO::getStrategyId));
            List<QualityReportStrategyConditionPO> dataList = null;
            for (QualityReportStrategy qualityReportStrategy : pageList) {
                dataList = dataMap.get(qualityReportStrategy.getId());
                if (!CollectionUtils.isEmpty(dataList)) {
                    // 按照条件类型分组
                    Map<Integer, List<QualityReportStrategyConditionPO>> collect =
                            dataList.stream().collect(Collectors.groupingBy(QualityReportStrategyConditionPO::getConditionType));
                    if (!CollectionUtils.isEmpty(collect)) {
                        // 获取条件
                        List<QualityReportStrategyConditionPO> groups = collect.get(QualityReportStrategyConditionEnum.GROUP_CONDITION.getCode());
                        if (!CollectionUtils.isEmpty(collect)) {
                            qualityReportStrategy.setGroupIds(groups.stream().map(QualityReportStrategyConditionPO::getConditionValue).collect(Collectors.joining(",")));
                        }
                    }
                }
            }
        }
        return pageList;
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveQualityReportStrategyCondition(QualityReportStrategy qualityReportStrategy) {
        if (StringUtils.isNotBlank(qualityReportStrategy.getGroupIds())) {
            // 添加分组条件
            List<Integer> groupIds = ListUtils.StringToList(qualityReportStrategy.getGroupIds());
            List<QualityReportStrategyConditionPO> lists = Lists.newLinkedList();
            for (Integer groupId : groupIds) {
                QualityReportStrategyConditionPO strategyConditionPO = new QualityReportStrategyConditionPO();
                strategyConditionPO.setConditionType(QualityReportStrategyConditionEnum.GROUP_CONDITION.getCode());
                strategyConditionPO.setConditionValue(String.valueOf(groupId));
                strategyConditionPO.setStrategyId(qualityReportStrategy.getId());
                strategyConditionPO.setCreateTime(LocalDateTime.now());
                lists.add(strategyConditionPO);
            }
            qualityReportStrategyConditionMapper.batchSave(lists);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> insert(QualityReportStrategy qualityReportStrategy) {
        qualityReportStrategy.setReportStatus(0);
        qualityReportStrategy.setStatus(0);
        qualityReportStrategy.setCreateTime(DateUtil.formatTime(new Date()));
        // 统计维度
        Integer statisticsType = qualityReportStrategy.getStatisticsType();
        if (Objects.isNull(statisticsType)) {
            qualityReportStrategy.setStatisticsType(TypeEnum.TYPE1.code());
        }
        qualityReportStrategyDao.insert(qualityReportStrategy);
        qualityReportStrategyService.saveQualityReportStrategyCondition(qualityReportStrategy);
        LogContent data = new LogContent();
        data.setId(qualityReportStrategy.getId() != null ? String.valueOf(qualityReportStrategy.getId()) : "");
        data.setName(qualityReportStrategy.getName());
        return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> update(QualityReportStrategy qualityReportStrategy) {
       /* if(qualityReportStrategy.getType() == 1 || qualityReportStrategy.getType() == 2 || qualityReportStrategy.getType() == 3){
            int res = qualityReportStrategyDao.queryCountByOrgId(qualityReportStrategy.getOrgId(),qualityReportStrategy.getType());
            if(res > 0){
                return new Result<>(MessageEnum.FAIL,localeMessage.getMessage("qualityReportStrategy.OORTCBSFTSE"));
            }
        }*/
        // 开始和结束时间不相等时，就把 ReportStatus 修改为0 ，让报表重新自动生成
        Map<String, Object> entityMap = qualityReportStrategyDao.queryDataById(qualityReportStrategy.getId());
        if (!CollectionUtils.isEmpty(entityMap)) {
            boolean equals = false;
            Object startTime = entityMap.getOrDefault("startTime", null);
            if (Objects.nonNull(startTime)) {
                String s = DateUtil.formatTime((Date) startTime);
                if (!s.equals(qualityReportStrategy.getStartTime())) {
                    equals = true;
                }
            }
            if (!equals) {
                Object endTime = entityMap.getOrDefault("endTime", null);
                if (Objects.nonNull(endTime)) {
                    String s = DateUtil.formatTime((Date) endTime);
                    if (!s.equals(qualityReportStrategy.getEndTime())) {
                        equals = true;
                    }
                }
            }
            if (equals) {
                qualityReportStrategy.setReportStatus(0);
            }
        }

        // 更新数据
        qualityReportStrategyDao.updateByPrimaryKey(qualityReportStrategy);

        if (Objects.nonNull(qualityReportStrategy.getId())) {
            // 先删除分组
            QualityReportStrategyConditionQuery conditionQuery = new QualityReportStrategyConditionQuery();
            conditionQuery.setStrategyId(qualityReportStrategy.getId());
            conditionQuery.setConditionType(QualityReportStrategyConditionEnum.GROUP_CONDITION.getCode());
            qualityReportStrategyConditionMapper.deleteBySelective(conditionQuery);
        }
        // 最后保存数据
        qualityReportStrategyService.saveQualityReportStrategyCondition(qualityReportStrategy);
        LogContent data = new LogContent();
        data.setId(qualityReportStrategy.getId() != null ? String.valueOf(qualityReportStrategy.getId()) : "");
        data.setName(qualityReportStrategy.getName());
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public Result<?> updateStatus(String ids, Integer status) {
        String[] arr = ids.split(",");
        List<Integer> listIds = new ArrayList<>();
        for (String id : arr) {
            Integer idNum = Integer.valueOf(id);
            int count = qualityReportStrategyDao.queryCountById(idNum);
            if (count == 0) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("qualityReportStrategy.idDoesNotExist"));
            }
            listIds.add(idNum);
        }
        qualityReportStrategyDao.updateStatus(listIds, status);
        LogContent data = new LogContent();
        data.setId(ids);
        data.setName(sysAuditLogQueryService.queryNameByIdsArr("quality_report_strategy", "name", "id", ids));
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public Map<String, Object> queryDataById(Integer id) {
        return qualityReportStrategyDao.queryDataById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> delete(String ids, User user) {
        Integer orgId = user.getOrgId();
        String[] arr = ids.split(",");
        List<Integer> listIds = new ArrayList<>();
        for (String id : arr) {
            int idNum = Integer.parseInt(id);
            listIds.add(idNum);
            Integer exist = qualityReportStrategyDao.checkExist(idNum, null);
            if (exist == 0) {
                continue;
            }
            // 检查每一个ID是否属于当前组织及下属组织
            List<Integer> childrenOrgAndDepartById = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
            exist = qualityReportStrategyDao.checkExistByOrgs(idNum, childrenOrgAndDepartById);
            if (exist == 0) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("qualityReportStrategy.TPIDNBTTCE"));
            }

        }
        LogContent data = new LogContent();
        data.setId(ids);
        data.setName(sysAuditLogQueryService.queryNameByIdsArr("quality_report_strategy", "name", "id", ids));
        // 删除本身的数据
        qualityReportStrategyDao.deleteByPrimaryKey(listIds);
        // 删除策略的所有条件数据
        if (!CollectionUtils.isEmpty(listIds)) {
            QualityReportStrategyConditionQuery conditionQuery = new QualityReportStrategyConditionQuery();
            conditionQuery.setStrategyIdAll(listIds);
            qualityReportStrategyConditionMapper.deleteBySelective(conditionQuery);
        }
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public Result<?> checkParam(QualityReportStrategy qualityReportStrategy) {

        Org org = qualityReportStrategyDao.getOrg(qualityReportStrategy.getOrgId());
        if (org == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.PETCO"));
        }

        Integer type = qualityReportStrategy.getType();
        if (type == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("qualityReportStrategy.PTCBE"));
        }
        if (qualityReportStrategy.getOrgId() == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.EICBE"));
        }
//        if (qualityReportStrategy.getId() != null) {
//            Integer checkExist = qualityReportStrategyDao.checkExist(qualityReportStrategy.getId(), qualityReportStrategy.getOrgId());
//            if (checkExist == 0) {
//                return new Result<>(MessageEnum.PARAMETER_ERROR, "策略ID不属于当前企业");
//            }
//        }
        String startTime = qualityReportStrategy.getStartTime();
        String endTime = qualityReportStrategy.getEndTime();
        if (type == FIGURE_4) {//自定义报表判断
            if (StringUtils.isBlank(startTime)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterStart"));
            }
            if (StringUtils.isBlank(endTime)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PleaseEnterEnd"));
            }
            Date start = DateUtil.str2DateTime(startTime, "yyyy-MM-dd");
            Date end = DateUtil.str2DateTime(endTime, "yyyy-MM-dd");
            if (start == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCST"));
            }
            if (end == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCET"));
            }
            if (start.compareTo(end) > 0) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.TSTCBGTTET"));
            }
            if (DateUtil.getDiffDays(start, end) > FIGURE_90) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.STAETSAOAW9D"));
            }
//           距离当前不能超过90天
//            if (DateUtil.getDiffDays(start, new Date()) > FIGURE_90) {
//                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.TSTIOATBEW9DOTCT"));
//            }
        }
        ResultCk result = CheckUtil.checkStringLength(qualityReportStrategy.getName(), 50);
        if (!result.isSuccess()) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("qualityReportStrategy.PolicyName").concat(result.getMsg()));
        }
        qualityReportStrategy.setName(XssUtils.clean(qualityReportStrategy.getName()));
        String remark = qualityReportStrategy.getRemark();
        if (StringUtils.isNotBlank(remark)) {
            result = CheckUtil.checkStringLength(remark, 200);
            if (!result.isSuccess()) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.Remark").concat(result.getMsg()));
            }
        }
        qualityReportStrategy.setRemark(XssUtils.clean(remark));
        String reportProvider = qualityReportStrategy.getReportProvider();
        if (StringUtils.isNotBlank(reportProvider)) {
            result = CheckUtil.checkStringLength(reportProvider, 50);
            if (!result.isSuccess()) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.ReportProvider").concat(result.getMsg()));
            }
            qualityReportStrategy.setReportProvider(XssUtils.clean(reportProvider));
        } else {
            qualityReportStrategy.setReportProvider(getProviderName(qualityReportStrategy.getOrgId()));
        }
        Integer repeatCheck = qualityReportStrategyDao.repeatCheck(qualityReportStrategy.getId(), qualityReportStrategy.getOrgId(), qualityReportStrategy.getName());
        if (repeatCheck > 0) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("qualityReportStrategy.TSRNAE"));
        }
        if (qualityReportStrategy.getId() != null) {
            Integer exist = qualityReportStrategyDao.checkExist(qualityReportStrategy.getId(), null);
            if (exist == 0) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("qualityReportStrategy.PolicyDeleted"));
            }
        }
        // 校验同企业下是否存在同一类型策略,自定义除外
        /*if (qualityReportStrategy.getType() != FIGURE_4) {
            Integer strategy = qualityReportStrategyDao.checkStrategyByType(qualityReportStrategy.getType(), qualityReportStrategy.getOrgId(), qualityReportStrategy.getId());
            if (strategy > 0) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("qualityReportStrategy.APOTTAE"));
            }
        }*/
        // 自定义类型策略开始和结束时间只允许选择日期，所以在此处理时分秒
        if (qualityReportStrategy.getType() == FIGURE_4) {
            qualityReportStrategy.setStartTime(startTime.split(" ")[0] + " 00:00:00");
            qualityReportStrategy.setEndTime(endTime.split(" ")[0] + " 00:00:00");
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    public String getProviderName(Integer orgId) {
        String name = "";
        Org org = qualityReportStrategyDao.getOrg(orgId);
        if (Objects.isNull(org)) {
            // org 等于 null ， 则为网丁公司账号 ，取第一个tree_level为1的组织名称
            Org orgLevelOneFirst = qualityReportStrategyDao.getLevelOneFirst();
            if (Objects.nonNull(orgLevelOneFirst)) {
                name = orgLevelOneFirst.getOrgName();
            }
        } else {
            name = org.getOrgName();
        }
        return name;
    }

}
