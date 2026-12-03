package com.wdkj.plugs.group.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.group.dao.GroupMapper;
import com.wdkj.plugs.group.service.IGroupService;
import com.wdkj.plugs.model.bo.GroupQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;


@Service
public class GroupServiceImpl implements IGroupService {
    @Autowired
    private LocaleMessage localeMessage;
    @Autowired
    private GroupMapper groupMapper;
    @Autowired
    public IOrgQueryService orgQueryService;

    private Integer SNMP_TASK = 1;//中继任务
    private Integer PROBE_TASK = 2;//探针任务
    private Integer SPEC_TASK = 5;//专线任务
    private Integer DEVICE = 6;//设备

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.GROUP)
    public PageList<Map<String, Object>> list(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        if (Objects.nonNull(groupQuery.getOrgId())) {
            List<Integer> childrenOrgIds = orgQueryService.findChildrenOrgAndDepartById(groupQuery.getOrgId(), user);
            groupQuery.setChildrenOrgIds(childrenOrgIds);
        }


        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        Integer userId = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            userId = null;
        } else {
            int roleRange = user.getRoleRange();
            if (Role.AUTH_PERM_ALL == roleRange) {
                userId = null;
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                userId = null;
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                orgIds = null;
                userId = user.getId();
            }
        }

        Integer queryListState = groupQuery.getQueryListState();
        PageList<Map<String, Object>> pageList = null;
        if (Objects.nonNull(queryListState) && TypeEnum.TYPE1.code() == queryListState) {
            // 查询分组管理列表数据
            pageList = groupMapper.queryByPage(orgIds, userId, groupQuery, pageBounds);
        } else {
            pageList = groupMapper.queryListAll(orgIds, userId, groupQuery, pageBounds);
        }
        for (Map<String, Object> map : pageList) {
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                if (entry.getValue() instanceof String) {
                    String value = (String) entry.getValue();
                    String replacedValue = value.replace(" ", "\u00a0");
                    entry.setValue(replacedValue);
                }
            }
        }
        return pageList;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void save(Group group) {

        group.setCreateTime(new Date());
        group.setDeleteFlag(0);
        groupMapper.insert(group);
    }


    @Transactional(rollbackFor = Exception.class)
    @Override
    public void update(Group group) {
        groupMapper.updateByPrimaryKeySelective(group);
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String ids) {
        List<Integer> idList = ListUtils.StringToList(ids);
        for (Integer id : idList) {
            groupMapper.deleteByPrimaryKey(id);
            groupMapper.deleteQualityReportStrategyConditionByGroupId(id);
            //删除消息配置任务信息
            List<Map<String, String>> taskIdsList = groupMapper.getMsgConfigCon(String.valueOf(id));
            if (taskIdsList != null && taskIdsList.size() > 0) {
                for (Map<String, String> map : taskIdsList) {
                    String taskIds = map.get("probeTaskIds");
                    List<Integer> idsList = ListUtils.StringToList(taskIds);
                    idsList.remove(id);
                    int id1 = Integer.parseInt(String.valueOf(map.get("id")));
                    groupMapper.updateMsgConById(id1, StringUtils.join(idsList, ","));
                }
            }
        }
    }

    @Override
    public PageList<Map<String, Object>> groupSnmpList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);

        List<Integer> orgIds = new ArrayList<>(1);
        Group group = groupMapper.selectByPrimaryKey(groupQuery.getId());
        if (Objects.nonNull(group)) {
            orgIds.add(group.getOrgId());
        }
        PageList<Map<String, Object>> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = groupMapper.groupSnmpList(orgIds, null, groupQuery, pageBounds);
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                pageList = groupMapper.groupSnmpList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                pageList = groupMapper.groupSnmpList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                pageList = groupMapper.groupSnmpList(orgIds, user.getId(), groupQuery, pageBounds);
            }
        }
        if (pageList != null) {
            pageList.forEach(it2 -> {
                // 替换成用户输入的值
                it2.put("getherIp", it2.getOrDefault("showIp", ""));
                it2.put("devIp", it2.getOrDefault("showDevIp", ""));
                it2.remove("showIp");
                it2.remove("showDevIp");
                if (it2.containsKey(DEV_FACTORY) && it2.get(DEV_FACTORY) != null) {
                    it2.put("devFactory", it2.get(DEV_FACTORY));
                    it2.remove(DEV_FACTORY);
                }
                if (it2.containsKey(DEV_IP) && it2.get(DEV_IP) != null) {
                    it2.put("devIp", it2.get(DEV_IP));
                    it2.remove(DEV_IP);
                }
                if (it2.containsKey(DEV_MODEL) && it2.get(DEV_MODEL) != null) {
                    it2.put("devModel", it2.get(DEV_MODEL));
                    it2.remove(DEV_MODEL);
                }
                if (it2.containsKey(DEV_NAME) && it2.get(DEV_NAME) != null) {
                    it2.put("devName", it2.get(DEV_NAME));
                    it2.remove(DEV_NAME);
                }
                if (it2.containsKey(GETHER_IP) && it2.get(GETHER_IP) != null) {
                    it2.put("getherIp", it2.get(GETHER_IP));
                    it2.remove(GETHER_IP);
                }
            });
        }
        return pageList;

    }

    @Override
    public PageList<Map<String, Object>> groupDeviceList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);

        List<Integer> orgIds = new ArrayList<>(1);
        Group group = groupMapper.selectByPrimaryKey(groupQuery.getId());
        if (Objects.nonNull(group)) {
            orgIds.add(group.getOrgId());
        }
        PageList<Map<String, Object>> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = groupMapper.groupDeviceList(orgIds, null, groupQuery, pageBounds);
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                pageList = groupMapper.groupDeviceList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                pageList = groupMapper.groupDeviceList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                pageList = groupMapper.groupDeviceList(orgIds, user.getId(), groupQuery, pageBounds);
            }
        }
        if (pageList != null) {
            //分组信息
            List<Group> groupList = groupMapper.groupAllList();
            Map<Integer,String> groupMap = new HashMap<>();
            if (!CollectionUtils.isEmpty(groupList)) {
                for (Group groupInfo : groupList) {
                    groupMap.put(groupInfo.getId(),groupInfo.getName());
                }
            }
            //组织机构信息
            List<Org> orgList = groupMapper.findOrgAllList();
            Map<Integer,String> orgMap = new HashMap<>();
            if (!CollectionUtils.isEmpty(orgList)) {
                for (Org org : orgList) {
                    orgMap.put(org.getId(),org.getOrgName());
                }
            }
            pageList.forEach(it2 -> {
                // 替换成用户输入的值
                it2.put("getherIp", it2.getOrDefault("showIp", ""));
                it2.put("devIp", it2.getOrDefault("showDevIp", ""));
                it2.remove("showIp");
                it2.remove("showDevIp");
                if (it2.containsKey(DEV_FACTORY) && it2.get(DEV_FACTORY) != null) {
                    it2.put("devFactory", it2.get(DEV_FACTORY));
                    it2.remove(DEV_FACTORY);
                }
                if (it2.containsKey(DEV_IP) && it2.get(DEV_IP) != null) {
                    it2.put("devIp", it2.get(DEV_IP));
                    it2.remove(DEV_IP);
                }
                if (it2.containsKey(DEV_NAME) && it2.get(DEV_NAME) != null) {
                    it2.put("devName", it2.get(DEV_NAME));
                    it2.remove(DEV_NAME);
                }
                if (it2.containsKey(GETHER_IP) && it2.get(GETHER_IP) != null) {
                    it2.put("getherIp", it2.get(GETHER_IP));
                    it2.remove(GETHER_IP);
                }
                if (it2.containsKey("devtype") && it2.get("devtype") != null) {
                    it2.put("devType", it2.get("devtype"));
                    it2.remove("devtype");
                }
                //组织信息
                if (it2.containsKey("orgid") && it2.get("orgid") != null) {
                    Integer orgId = Integer.parseInt(String.valueOf(it2.get("orgid")));
                    it2.put("orgName", orgMap.get(orgId));
                    it2.remove("orgid");
                }
                //分组信息
                if (it2.containsKey("groupids") && it2.get("groupids") != null) {
                    List<String> groupIdsStr = Arrays.asList(String.valueOf(it2.get("groupids")).split(","));
                    if(!CollectionUtils.isEmpty(groupIdsStr)){
                        List<Integer> groupIds = groupIdsStr.stream().map(Integer::valueOf).collect(Collectors.toList());
                        List<String> groupNames = new ArrayList<>();
                        for(Integer groupId : groupIds){
                            if(groupMap.containsKey(groupId)){
                                groupNames.add(groupMap.get(groupId));
                            }
                        }
                        if(!CollectionUtils.isEmpty(groupNames)){
                            it2.put("groupName", groupNames.stream().collect(Collectors.joining(",")));
                            it2.remove("groupids");
                        }
                    }
                }

            });
        }
        return pageList;

    }

    @Override
    public PageList<Map<String, Object>> groupDialList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize) {
            List<Integer> orgIds = new ArrayList<>(1);
        Group group = groupMapper.selectByPrimaryKey(groupQuery.getId());
        if (Objects.nonNull(group)) {
            orgIds.add(group.getOrgId());
        }
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<Map<String, Object>> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = groupMapper.groupDialList(orgIds, null, groupQuery, pageBounds);
        } else {
            int roleRange = user.getRoleRange();
            if (Role.AUTH_PERM_ALL == roleRange) {
                pageList = groupMapper.groupDialList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                pageList = groupMapper.groupDialList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                pageList = groupMapper.groupDialList(orgIds, user.getId(), groupQuery, pageBounds);
            }
        }
        pageList.forEach(it2 -> {
            // 替换成用户输入的值
            it2.put("getherIp", it2.getOrDefault("showGetherIp", ""));
            it2.put("destIp", it2.getOrDefault("showDestIp", ""));
            it2.remove("showGetherIp");
            it2.remove("showDestIp");

            if (it2.containsKey(CONFIG_TYPE) && it2.get(CONFIG_TYPE) != null) {
                it2.put("configType", it2.get(CONFIG_TYPE));
                it2.remove(CONFIG_TYPE);
            }
            if (it2.containsKey(DEST_IP) && it2.get(DEST_IP) != null) {
                it2.put("destIp", it2.get(DEST_IP));
                it2.remove(DEST_IP);
            }
            if (it2.containsKey(DEST_IP_NAME) && it2.get(DEST_IP_NAME) != null) {
                it2.put("destIpName", it2.get(DEST_IP_NAME));
                it2.remove(DEST_IP_NAME);
            }
            if (it2.containsKey(DEST_PORT) && it2.get(DEST_PORT) != null) {
                it2.put("destPort", it2.get(DEST_PORT));
                it2.remove(DEST_PORT);
            }
            if (it2.containsKey(GETHER_IP) && it2.get(GETHER_IP) != null) {
                it2.put("getherIp", it2.get(GETHER_IP));
                it2.remove(GETHER_IP);
            }
            if (it2.containsKey(ROUTE_PATH) && it2.get(ROUTE_PATH) != null) {
                it2.put("routePath", it2.get(ROUTE_PATH));
                it2.remove(ROUTE_PATH);
            }
            if (it2.containsKey(SOURCE_PORT) && it2.get(SOURCE_PORT) != null) {
                it2.put("sourcePort", it2.get(SOURCE_PORT));
                it2.remove(SOURCE_PORT);
            }
            if (it2.containsKey(TASK_NUM) && it2.get(TASK_NUM) != null) {
                it2.put("taskNum", it2.get(TASK_NUM));
                it2.remove(TASK_NUM);
            }
        });
        return pageList;
    }

    @Override
    public PageList<Map<String, Object>> snmpList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        //根据分组id查询任务的ids
        List<Integer> taskIds = getTaskIds(groupQuery.getId(), groupQuery.getTaskType());
        groupQuery.setTaskIds(taskIds);
        List<Integer> orgIds = new ArrayList<>(1);
        Group group = groupMapper.selectByPrimaryKey(groupQuery.getId());
        if (Objects.nonNull(group)) {
            orgIds.add(group.getOrgId());
        }
        PageList<Map<String, Object>> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = groupMapper.snmpList(orgIds, null, groupQuery, pageBounds);
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                pageList = groupMapper.snmpList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                pageList = groupMapper.snmpList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                pageList = groupMapper.snmpList(orgIds, user.getId(), groupQuery, pageBounds);
            }
        }
        return pageList;
    }

    @Override
    public PageList<Map<String, Object>> deviceList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        List<Integer> orgIds = new ArrayList<>(1);
        Group group = groupMapper.selectByPrimaryKey(groupQuery.getId());
        if (Objects.nonNull(group)) {
            orgIds.add(group.getOrgId());
        }
        PageList<Map<String, Object>> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = groupMapper.deviceList(orgIds, null, groupQuery, pageBounds);
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                pageList = groupMapper.deviceList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                pageList = groupMapper.deviceList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                pageList = groupMapper.deviceList(orgIds, user.getId(), groupQuery, pageBounds);
            }
        }
        if (pageList != null) {
            //分组信息
            List<Group> groupList = groupMapper.groupAllList();
            Map<Integer,String> groupMap = new HashMap<>();
            if (!CollectionUtils.isEmpty(groupList)) {
                for (Group groupInfo : groupList) {
                    groupMap.put(groupInfo.getId(),groupInfo.getName());
                }
            }
            //组织机构信息
            List<Org> orgList = groupMapper.findOrgAllList();
            Map<Integer,String> orgMap = new HashMap<>();
            if (!CollectionUtils.isEmpty(orgList)) {
                for (Org org : orgList) {
                    orgMap.put(org.getId(),org.getOrgName());
                }
            }
            pageList.forEach(it2 -> {
                // 替换成用户输入的值
                it2.put("getherIp", it2.getOrDefault("showIp", ""));
                it2.put("devIp", it2.getOrDefault("showDevIp", ""));
                it2.remove("showIp");
                it2.remove("showDevIp");
                if (it2.containsKey(DEV_FACTORY) && it2.get(DEV_FACTORY) != null) {
                    it2.put("devFactory", it2.get(DEV_FACTORY));
                    it2.remove(DEV_FACTORY);
                }
                if (it2.containsKey(DEV_IP) && it2.get(DEV_IP) != null) {
                    it2.put("devIp", it2.get(DEV_IP));
                    it2.remove(DEV_IP);
                }
                if (it2.containsKey(DEV_NAME) && it2.get(DEV_NAME) != null) {
                    it2.put("devName", it2.get(DEV_NAME));
                    it2.remove(DEV_NAME);
                }
                if (it2.containsKey(GETHER_IP) && it2.get(GETHER_IP) != null) {
                    it2.put("getherIp", it2.get(GETHER_IP));
                    it2.remove(GETHER_IP);
                }
                if (it2.containsKey("devtype") && it2.get("devtype") != null) {
                    it2.put("devType", it2.get("devtype"));
                    it2.remove("devtype");
                }
                //组织信息
                if (it2.containsKey("orgid") && it2.get("orgid") != null) {
                    Integer orgId = Integer.parseInt(String.valueOf(it2.get("orgid")));
                    it2.put("orgName", orgMap.get(orgId));
                    it2.remove("orgid");
                }
                //分组信息
                if (it2.containsKey("groupids") && it2.get("groupids") != null) {
                    List<String> groupIdsStr = Arrays.asList(String.valueOf(it2.get("groupids")).split(","));
                    if(!CollectionUtils.isEmpty(groupIdsStr)){
                        List<Integer> groupIds = groupIdsStr.stream().map(Integer::valueOf).collect(Collectors.toList());
                        List<String> groupNames = new ArrayList<>();
                        for(Integer groupId : groupIds){
                            if(groupMap.containsKey(groupId)){
                                groupNames.add(groupMap.get(groupId));
                            }
                        }
                        if(!CollectionUtils.isEmpty(groupNames)){
                            it2.put("groupName", groupNames.stream().collect(Collectors.joining(",")));
                            it2.remove("groupids");
                        }
                    }
                }

            });
        }
        return pageList;
    }

    @Override
    public PageList<SpecialData> groupSpecList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize) {

        List<Integer> orgIds = new ArrayList<>(1);
        Group group = groupMapper.selectByPrimaryKey(groupQuery.getId());
        if (Objects.nonNull(group)) {
            orgIds.add(group.getOrgId());
        }

        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<SpecialData> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = groupMapper.groupSpecList(orgIds, null, groupQuery, pageBounds);
        } else {
            int roleRange = user.getRoleRange();
            if (Role.AUTH_PERM_ALL == roleRange) {
                pageList = groupMapper.groupSpecList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                pageList = groupMapper.groupSpecList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                pageList = groupMapper.groupSpecList(orgIds, user.getId(), groupQuery, pageBounds);
            }
        }

        List<SpecialTaskGroupPo> groupList = groupMapper.selectGroupAll();
        if (CollectionUtils.isEmpty(groupList)) {
            groupList = new ArrayList<>();
        }

        for (SpecialData specialData : pageList) {
            // 转换成前端显示的show
            specialData.copyAttribute();
            List<SpecialTaskGroupPo> groupInfosMap = groupList.stream().filter(it -> it.getTaskId().equals(specialData.getId())).collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(groupInfosMap)) {
                List<Integer> groupIds = groupInfosMap.stream().map(m -> m.getGroupId()).collect(Collectors.toList());
                String groupName = groupInfosMap.stream().map(m -> m.getGroupName()).collect(Collectors.joining(","));
                specialData.setGroupIds(groupIds);
                specialData.setGroupNames(groupName);
            }
        }

        return pageList;
    }

    public List<Integer> getTaskIds(Integer groupId, Integer taskType) {
        List<Integer> ids = new ArrayList<Integer>(50);
        if (taskType == SNMP_TASK) {
            ids = groupMapper.getSnmpTaskIdsByGroupId(groupId);
        } else if (taskType == PROBE_TASK) {
            ids = groupMapper.getProbeTaskIdsByGroupId(groupId);
        }else if (taskType == DEVICE) {
            ids = groupMapper.getDeviceByGroupId(groupId);
        }else {
            ids = groupMapper.getSpecTaskIdsByGroupId(groupId);
        }
        return ids;
    }

    @Override
    public PageList<Map<String, Object>> dialList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        //根据分组id查询任务的ids
        List<Integer> taskIds = getTaskIds(groupQuery.getId(), groupQuery.getTaskType());
        groupQuery.setTaskIds(taskIds);
        PageList<Map<String, Object>> pageList = null;
        List<Integer> orgIds = new ArrayList<>(1);
        Group group = groupMapper.selectByPrimaryKey(groupQuery.getId());
        if (Objects.nonNull(group)) {
            orgIds.add(group.getOrgId());
        }
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = groupMapper.dialList(orgIds, null, groupQuery, pageBounds);
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                pageList = groupMapper.dialList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                pageList = groupMapper.dialList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                pageList = groupMapper.dialList(orgIds, null, groupQuery, pageBounds);
            }
        }
        pageList.forEach(it2 -> {
            // 替换成用户输入的值
            it2.put("getherIp", it2.getOrDefault("showDetherIp", ""));
            it2.put("destIp", it2.getOrDefault("showDestIp", ""));
            it2.remove("showDetherIp");
            it2.remove("showDestIp");

            if (it2.containsKey(CONFIG_TYPE) && it2.get(CONFIG_TYPE) != null) {
                it2.put("configType", it2.get(CONFIG_TYPE));
                it2.remove(CONFIG_TYPE);
            }
            if (it2.containsKey(DEST_IP) && it2.get(DEST_IP) != null) {
                it2.put("destIp", it2.get(DEST_IP));
                it2.remove(DEST_IP);
            }
            if (it2.containsKey(DEST_IP_NAME) && it2.get(DEST_IP_NAME) != null) {
                it2.put("destIpName", it2.get(DEST_IP_NAME));
                it2.remove(DEST_IP_NAME);
            }
            if (it2.containsKey(DEST_PORT) && it2.get(DEST_PORT) != null) {
                it2.put("destPort", it2.get(DEST_PORT));
                it2.remove(DEST_PORT);
            }
            if (it2.containsKey(GETHER_IP) && it2.get(GETHER_IP) != null) {
                it2.put("getherIp", it2.get(GETHER_IP));
                it2.remove(GETHER_IP);
            }
            if (it2.containsKey(ROUTE_PATH) && it2.get(ROUTE_PATH) != null) {
                it2.put("routePath", it2.get(ROUTE_PATH));
                it2.remove(ROUTE_PATH);
            }
            if (it2.containsKey(SOURCE_PORT) && it2.get(SOURCE_PORT) != null) {
                it2.put("sourcePort", it2.get(SOURCE_PORT));
                it2.remove(SOURCE_PORT);
            }
            if (it2.containsKey(TASK_NUM) && it2.get(TASK_NUM) != null) {
                it2.put("taskNum", it2.get(TASK_NUM));
                it2.remove(TASK_NUM);
            }
        });
        return pageList;
    }

    @Override
    public PageList<SpecialData> specList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize) {
        //根据分组id查询任务的ids
        List<Integer> taskIds = getTaskIds(groupQuery.getId(), groupQuery.getTaskType());
        groupQuery.setTaskIds(taskIds);

        if (Objects.nonNull(groupQuery.getOperator())) {
            if (groupQuery.getOperator() == 0) {
                groupQuery.setOperator(null);
            }
        }

        List<Integer> orgIds = new ArrayList<>(1);
        if (Objects.nonNull(groupQuery.getOrgId())) {
            orgIds.add(groupQuery.getOrgId());
        } else {
            Group group = groupMapper.selectByPrimaryKey(groupQuery.getId());
            if (Objects.nonNull(group)) {
                orgIds.add(group.getOrgId());
            }
        }

        if (!CollectionUtils.isEmpty(groupQuery.getGroupIds())) {
            List<Integer> specialIds = groupMapper.selectSpecialIdByGroupIds(groupQuery.getGroupIds());
            if (CollectionUtils.isEmpty(specialIds)) {
                groupQuery.setSpecIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
            } else {
                groupQuery.setSpecIds(specialIds);
            }
        }

        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<SpecialData> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = groupMapper.specList(orgIds, null, groupQuery, pageBounds);
        } else {
            int roleRange = user.getRoleRange();
            if (Role.AUTH_PERM_ALL == roleRange) {
                pageList = groupMapper.specList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                pageList = groupMapper.specList(orgIds, null, groupQuery, pageBounds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                pageList = groupMapper.specList(orgIds, user.getId(), groupQuery, pageBounds);
            }
        }

        List<SpecialTaskGroupPo> groupList = groupMapper.selectGroupAll();
        if (CollectionUtils.isEmpty(groupList)) {
            groupList = new ArrayList<>();
        }

        for (SpecialData specialData : pageList) {
            // 转换成前端显示的show
            specialData.copyAttribute();
            List<SpecialTaskGroupPo> groupInfosMap = groupList.stream().filter(it -> it.getTaskId().equals(specialData.getId())).collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(groupInfosMap)) {
                List<Integer> groupIds = groupInfosMap.stream().map(m -> m.getGroupId()).collect(Collectors.toList());
                String groupName = groupInfosMap.stream().map(m -> m.getGroupName()).collect(Collectors.joining(","));
                specialData.setGroupIds(groupIds);
                specialData.setGroupNames(groupName);
            }
        }

        return pageList;
    }

    @Override
    public Group getById(Integer id) {
        return groupMapper.selectByPrimaryKey(id);
    }

    //验证名称是否重复	
    @Override
    public boolean isHasName(Group group) {
        Integer count = 0;
        if (group.getId() == null) {//新增
            count = groupMapper.getCountByName(group.getName(), null, group.getOrgId());
        } else {  //修改
            count = groupMapper.getCountByName(group.getName(), group.getId(), group.getOrgId());
        }
        if (count > 0) {
            return true;
        }
        return false;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void delTask(String ids, Integer taskType, Integer groupId) {
        List<Integer> idList = ListUtils.StringToList(ids);
        if (taskType.intValue() == SNMP_TASK.intValue()) {
            groupMapper.deleteSnmpTask(idList, groupId);//中继
            //修改设备管理的分组
            for (Integer taskId : idList) {
                Integer devId = groupMapper.getSnmpDevInfoDevIdById(taskId);
                if (null != devId) {
                    String groupIds = groupMapper.getDeviceGroupIdsById(devId);
                    String newGroupIds = "";
                    if (StringUtils.isNotBlank(groupIds)) {
                        List<String> newGroupIdsList = new ArrayList<>();
                        List<String> groupIdsList = Arrays.asList(groupIds.split(","));
                        String groupIdStr = String.valueOf(groupId);
                        if (groupIdsList.contains(groupIdStr)) {
                            newGroupIdsList.addAll(groupIdsList);
                            newGroupIdsList.remove(groupIdStr);
                            newGroupIds = newGroupIdsList.stream().collect(Collectors.joining(","));
                            groupMapper.updateDeviceGroupIdByIdAndGroupId(devId, newGroupIds);
                        }
                    } else {
                        newGroupIds = String.valueOf(groupId);
                        groupMapper.updateDeviceGroupIdByIdAndGroupId(devId, newGroupIds);
                    }
                }
            }
        } else if (taskType.intValue() == PROBE_TASK.intValue()) {
            // 拨测
            groupMapper.deleteProbeTask(idList, groupId);
        }else if(taskType.intValue() == DEVICE.intValue()){
            //删除中继任务分组
            deleteSnmpTaskGroupByDevIdAndGroupId(groupId, idList);
            //删除RPing分组关联关系
            groupMapper.deleteRpingTask(idList, groupId);
        }else {
            // 专线
            groupMapper.deleteSpecdataTask(idList, groupId);
        }

    }

    /**
     * 删除中继任务分组
     * @param groupId
     * @param idList
     */
    private void deleteSnmpTaskGroupByDevIdAndGroupId(Integer groupId, List<Integer> deviceIds) {
        groupMapper.deleteSnmpTaskGroupByDevIdGroupId(deviceIds, groupId);//中继
        //修改设备管理的分组
        for (Integer devId : deviceIds) {
            if (null != devId) {
                String groupIds = groupMapper.getDeviceGroupIdsById(devId);
                String newGroupIds = "";
                if (StringUtils.isNotBlank(groupIds)) {
                    List<String> newGroupIdsList = new ArrayList<>();
                    List<String> groupIdsList = Arrays.asList(groupIds.split(","));
                    String groupIdStr = String.valueOf(groupId);
                    if (groupIdsList.contains(groupIdStr)) {
                        newGroupIdsList.addAll(groupIdsList);
                        newGroupIdsList.remove(groupIdStr);
                        newGroupIds = newGroupIdsList.stream().collect(Collectors.joining(","));
                        groupMapper.updateDeviceGroupIdByIdAndGroupId(devId, newGroupIds);
                    }
                } else {
                    newGroupIds = String.valueOf(groupId);
                    groupMapper.updateDeviceGroupIdByIdAndGroupId(devId, newGroupIds);
                }
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void addTask(String ids, Integer taskType, Integer groupId) {
        List<Integer> idList = ListUtils.StringToList(ids);
        for (Integer taskId : idList) {
            if (taskType.intValue() == SNMP_TASK.intValue()) {//中继
                groupMapper.addSnmpTaskByGroupId(taskId, groupId);
                //修改设备管理的分组
                Integer devId = groupMapper.getSnmpDevInfoDevIdById(taskId);
                if (null != devId) {
                    String groupIds = groupMapper.getDeviceGroupIdsById(devId);
                    String newGroupIds = "";
                    if (StringUtils.isNotBlank(groupIds)) {
                        List<String> newGroupIdsList = new ArrayList<>();
                        List<String> groupIdsList = Arrays.asList(groupIds.split(","));
                        String groupIdStr = String.valueOf(groupId);
                        if (!groupIdsList.contains(groupIdStr)) {
                            newGroupIdsList.addAll(groupIdsList);
                            newGroupIdsList.add(groupIdStr);
                            newGroupIds = newGroupIdsList.stream().collect(Collectors.joining(","));
                            groupMapper.updateDeviceGroupIdByIdAndGroupId(devId, newGroupIds);
                        }
                    } else {
                        newGroupIds = String.valueOf(groupId);
                        groupMapper.updateDeviceGroupIdByIdAndGroupId(devId, newGroupIds);
                    }
                }
            }else if (taskType.intValue() == DEVICE.intValue()) {
                /*groupMapper.addSnmpTaskByGroupId(taskId, groupId);*/
                //修改设备管理的分组
                Integer devId = taskId;
                if (null != devId) {
                    String groupIds = groupMapper.getDeviceGroupIdsById(devId);
                    String newGroupIds = "";
                    if (StringUtils.isNotBlank(groupIds)) {
                        List<String> newGroupIdsList = new ArrayList<>();
                        List<String> groupIdsList = Arrays.asList(groupIds.split(","));
                        String groupIdStr = String.valueOf(groupId);
                        if (!groupIdsList.contains(groupIdStr)) {
                            newGroupIdsList.addAll(groupIdsList);
                            newGroupIdsList.add(groupIdStr);
                            newGroupIds = newGroupIdsList.stream().collect(Collectors.joining(","));
                            groupMapper.updateDeviceGroupIdByIdAndGroupId(devId, newGroupIds);
                        }
                    } else {
                        newGroupIds = String.valueOf(groupId);
                        groupMapper.updateDeviceGroupIdByIdAndGroupId(devId, newGroupIds);
                    }
                }
            }else if (taskType.intValue() == PROBE_TASK.intValue()) {
                groupMapper.addProbeTaskByGroupId(taskId, groupId);//拨测
            } else {
                groupMapper.addSpecdataTaskByGroupId(taskId, groupId);//专线
            }
        }
    }

    @Override
    public boolean isDelTaskByIds(String ids, Integer taskType) {
        List<Integer> idList = ListUtils.StringToList(ids);
        for (Integer id : idList) {
            if (taskType.intValue() == SNMP_TASK.intValue()) {//中继
                SnmpDevInfo task = groupMapper.getSnmpTaskById(id);
                if (task == null) {
                    return true;
                }
            } else if (taskType.intValue() == PROBE_TASK.intValue()) {//拨测
                SysDialConfig task = groupMapper.getProbeTaskById(id);
                if (task == null) {
                    return true;
                }
            } else {//专线
                SpecialData task = groupMapper.getSpecDataById(id);
                if (task == null) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public Result<?> delValidationGroup(String ids) {
        try {
            List<Integer> idList = ListUtils.StringToList(ids);
            for (Integer id : idList) {
                if (id < 0) {
                    return new Result<>(MessageEnum.FAIL, MessageEnum.DATA_IS_DELETE.lable());
                }
                Group group = getById(id);
                if (group == null) {
                    return new Result<>(MessageEnum.DATA_IS_DELETE, MessageEnum.DATA_IS_DELETE.lable());
                }
                //判断分组下是否有任务关联
                /*List<Integer> snmpTaskIds = getTaskIds(id, SNMP_TASK);
                if (snmpTaskIds.size() > 0) {
                    return new Result<>(MessageEnum.GROUP_TASK_IS_NOT_DELETE, MessageEnum.GROUP_TASK_IS_NOT_DELETE.lable());
                }*/
                List<Integer> snmpTaskIds = getTaskIds(id, DEVICE);
                if (snmpTaskIds.size() > 0) {
                    return new Result<>(MessageEnum.GROUP_TASK_IS_NOT_DELETE, MessageEnum.GROUP_TASK_IS_NOT_DELETE.lable());
                }
                List<Integer> probeTaskIds = getTaskIds(id, PROBE_TASK);
                if (probeTaskIds.size() > 0) {
                    return new Result<>(MessageEnum.GROUP_TASK_IS_NOT_DELETE, MessageEnum.GROUP_TASK_IS_NOT_DELETE.lable());
                }
                // 专线判断
                List<Integer> specTaskIds = getTaskIds(id, SPEC_TASK);
                if (specTaskIds.size() > 0) {
                    return new Result<>(MessageEnum.GROUP_TASK_IS_NOT_DELETE, MessageEnum.GROUP_TASK_IS_NOT_DELETE.lable());
                }
                String topologyName = groupMapper.getToPoGroupSize(id);
                if (topologyName != null) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("group.GAPTM") + topologyName + localeMessage.getMessage("group.PCTAFATDI"));
                }
            }
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.DATA_IS_DELETE.lable());
        }
    }

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.GROUP)
    public List<Group> groupList(Integer orgId) {
        return groupMapper.groupList(orgId);
    }

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.GROUP)
    public List<Group> groupListByOrgIdAll(List<Integer> orgIds) {
        return groupMapper.groupListByOrgIdAll(orgIds);
    }

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.GROUP)
    public List<Group> groupAllList() {
        return groupMapper.groupAllList();
    }

    @Override
    public SysDialConfig getProbeTaskById(Integer id) {
        SysDialConfig probeTaskById = groupMapper.getProbeTaskById(id);
        return probeTaskById;
    }

    @Override
    public SnmpDevInfo getSnmpById(Integer id) {
        SnmpDevInfo snmpTaskById = groupMapper.getSnmpTaskById(id);
        return
                snmpTaskById;
    }

    @Override
    public SpecialData getSpecDataById(Integer id) {
        return groupMapper.getSpecDataById(id);
    }

    @Override
    public Device getDeviceById(Integer id) {
        return groupMapper.getDeviceById(id);
    }
}
