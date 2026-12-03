package com.wdkj.plugs.testspeed.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.model.po.TestspeedRecord;
import com.wdkj.plugs.model.po.TestspeedRules;
import com.wdkj.plugs.model.po.TestspeedServer;
import com.wdkj.plugs.testspeed.dao.TestSpeedMapper;
import com.wdkj.plugs.testspeed.service.ITestSpeedService;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.string.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(rollbackFor = Exception.class)
public class TestSpeedImpl implements ITestSpeedService {
	@Autowired
	private LocaleMessage localeMessage;

    @Autowired
    private TestSpeedMapper testSpeedMapper;
    @Autowired
    private ISecretKeyService secretKeyService;

    @Override
    public PageList<TestspeedRecord> getPage(List<Integer> orgIds, Integer creatorId,
                                             String startTime, String endTime, Integer speedType, Integer terminalType, Integer orgId, String datas, Integer pageNo, Integer pageSize) {

        // 目前在内存中分页，这个数据应该不是很大。
        String dataStrs = datas;
        List<TestspeedRecord> record = testSpeedMapper.getPage(orgIds, creatorId, startTime, endTime, speedType, terminalType, orgId, null);
        if (CollectionUtils.isEmpty(record)) {
            return new PageList<>(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0));
        }
        if (StringUtils.isNotEmpty(dataStrs)) {
            record = record.stream().filter(speedRecord -> {

                String locIp = org.apache.commons.lang3.StringUtils.defaultIfBlank(speedRecord.getLocIp(), "");
                String serverName = org.apache.commons.lang3.StringUtils.defaultIfBlank(speedRecord.getServerName(), "");
                String passSpecial = org.apache.commons.lang3.StringUtils.defaultIfBlank(speedRecord.getPassSpecial(), "");
                String userName = secretKeyService.enAnddeByServer(speedRecord.getCreatorName(), 2);

                if ((locIp.contains(dataStrs)) ||
                        (serverName.contains(dataStrs)) ||
                        (passSpecial.contains(dataStrs)) ||
                        (userName.contains(dataStrs))) {
                    return true;
                }
                return false;

            }).collect(Collectors.toList());
        }
        formatSpeedRecords(record);
        int totalCount = record.size();
        List<List<TestspeedRecord>> partition = Lists.partition(record, pageSize);
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0));
        }
        if (pageNo > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, totalCount));
        }
        return new PageList(partition.get(pageNo - 1), new Paginator(pageNo, pageSize, totalCount));
    }

    /**
     * 处理上传下载数据四舍五入
     * @param records
     * @return
     */
    public List<TestspeedRecord> formatSpeedRecords(List<TestspeedRecord> records) {
        List<TestspeedRecord> formattedRecords = new ArrayList<>();
        for (TestspeedRecord record : records) {
            if(StringUtils.isNotBlank(record.getUplodSpeed())){
                BigDecimal uplodSpeedStr = new BigDecimal(record.getUplodSpeed());
                record.setUplodSpeed(uplodSpeedStr.setScale(2, RoundingMode.HALF_UP).toString());// 四舍五入到两位小数
            }
            if(StringUtils.isNotBlank(record.getDownloadSpeed())){
                BigDecimal downloadSpeedStr = new BigDecimal(record.getDownloadSpeed());
                record.setDownloadSpeed(downloadSpeedStr.setScale(2, RoundingMode.HALF_UP).toString());// 四舍五入到两位小数
            }

            formattedRecords.add(record);
        }
        return formattedRecords;
    }


    @Override
    public Integer getByIds(String[] idss) {
        return testSpeedMapper.getByIds(idss);
    }

    @Override
    public void delete(String[] idss) {
        testSpeedMapper.delete(idss);
    }

    @Override
    public List<TestspeedServer> findServer(List<Integer> orgIds, Integer creatorId) {
        List<TestspeedServer> resultList = testSpeedMapper.findServer(orgIds, creatorId) ;
        for (TestspeedServer testspeedServer : resultList) {
            if(IpVerify.verifyIPv6(testspeedServer.getServerIp())){
                testspeedServer.setServerIp("[" + testspeedServer.getServerIp() + "]");
            }
        }
        return testSpeedMapper.findServer(orgIds, creatorId);
    }

    @Override
    public Map<String, Object> findRulesByUserId(Integer creatorId) {
        return testSpeedMapper.findRulesByUserId(creatorId);
    }

    @Override
    public List<Map<String, Object>> getSpecials(String[] datas, Integer userId) {
        List<Integer> orgIds = new ArrayList<>();
        Integer creatorId = null;
        if (userId != null) {
            List<Map<String, Object>> uses = testSpeedMapper.getUserRoleRange(userId);
            for (int i = 0; i < uses.size(); i++) {
                String roler = uses.get(i).get("roleRange") + "";
                Integer roleRange = Integer.parseInt(roler);
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(uses.get(i).get("userName") + "")) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        List<Integer> orgId = testSpeedMapper.getOrgsByOrgId(uses.get(i).get("orgId") + "");
                        orgId.add(Integer.parseInt(uses.get(i).get("orgId") + ""));
                        orgIds.addAll(orgId);
                    } else {
                        creatorId = userId;
                    }
                }
            }
        }
        if (orgIds.size() == 0) orgIds = null;
        List<Map<String, Object>> list = testSpeedMapper.getSpecials(datas, orgIds, creatorId);
        return list;
    }

    @Override
    public List<Map<String, Object>> findDictByType(String type) {
        return testSpeedMapper.findDictByType(type);
    }

    @Override
    public void addRecord(TestspeedRecord record) {
        TestspeedRecord cord = testSpeedMapper.getByCode(record.getCode());
        if (cord == null) {
            testSpeedMapper.addRecord(record);
        } else {
            testSpeedMapper.updRecord(record);
        }

    }

    @Override
    public void addRules(TestspeedRules rules) {
        if (rules.getId() == null) {
            testSpeedMapper.addRules(rules);
        } else {
            testSpeedMapper.updateRules(rules);
        }

    }

    @Override
    public int getByServerId(Integer serverId) {

        return testSpeedMapper.getByServerId(serverId);
    }

    /**
     * 修改数据验证有效性
     *
     * @param netDataDiscover
     * @param statusFlag
     * @param user
     * @return
     */
    @Override
    public Result<?> updateValidationLocIp(String locIp, boolean statusFlag, User user) {
        if (StringUtils.isEmpty(locIp)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.TLIFII"));
        }
        try {
            int locIpNum = Integer.parseInt(locIp);
            if (0 <= locIpNum) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.TLIFII"));
            }
        } catch (Exception e) {
            return new Result<>(MessageEnum.SUCCESS);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 修改数据验证有效性
     *
     * @param netDataDiscover
     * @param statusFlag
     * @param user
     * @return
     */
    @Override
    public Result<?> updateValidationServerIp(String serverIp, boolean statusFlag, User user) {
        if (StringUtils.isNotEmpty(serverIp)) {
            try {
                int serverIpNum = Integer.parseInt(serverIp);
                if (0 <= serverIpNum) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeed.TLIFII"));
                }
            } catch (Exception e) {
                return new Result<>(MessageEnum.SUCCESS);
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }
}
