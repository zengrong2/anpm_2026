package com.wdkj.plugs.testspeed.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.dao.InternationalizationControlDao;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.BackgroundImageQuery;
import com.wdkj.plugs.model.bo.TestSpeedServerConfigureQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.BackgroundImageVo;
import com.wdkj.plugs.model.vo.TestSpeedServerConfigureVo;
import com.wdkj.plugs.model.vo.TestspeedServerUsableTimeVo;
import com.wdkj.plugs.testspeed.dao.PcTestSpeedMapper;
import com.wdkj.plugs.testspeed.dao.TestSpeedServerDao;
import com.wdkj.plugs.testspeed.service.IPcTestSpeedService;
import com.wdkj.plugs.testspeed.service.ITestSpeedServerService;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IPCheckUtil;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_10;

@Service
@Transactional(rollbackFor = Exception.class)
public class TestSpeedServerServiceImpl implements ITestSpeedServerService {
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private TestSpeedServerDao testSpeedServerDao;

    @Autowired
    private IOrgQueryService orgQueryService;

    @Resource
    private IDataTableQueryService dataTableQueryService;

    @Autowired
    private InternationalizationControlService internationalizationControlService;

    @Resource
    private ILanguageConfigService languageConfigService;

    private static final String SERVER_CODE = "2020";


    @Override
    public PageList<TestSpeedServerConfigureVo> getPageList(TestSpeedServerConfigureQuery testSpeedServerConfigureQuery) {
        PageBounds pageBounds = new PageBounds(testSpeedServerConfigureQuery.getPageNo(), testSpeedServerConfigureQuery.getPageSize());
        PageList<TestSpeedServerConfigureVo> pageList = testSpeedServerDao.getPageList(testSpeedServerConfigureQuery, pageBounds);
        Map<Integer,String> timeListMap = new HashMap<>();
        List<TestspeedServerUsableTimeVo> testspeedServerUsableTimeVos = testSpeedServerDao.findTestspeedServerUsableTimeVo();
        if(!CollectionUtils.isEmpty(testspeedServerUsableTimeVos)){
            for (TestspeedServerUsableTimeVo testspeedServerUsableTimeVo:testspeedServerUsableTimeVos) {
                timeListMap.put(testspeedServerUsableTimeVo.getTestspeedServerId(),testspeedServerUsableTimeVo.getTime());
            }
        }
        if(!CollectionUtils.isEmpty(pageList)){
            for (TestSpeedServerConfigureVo testSpeedServerConfigureVo:pageList) {
                testSpeedServerConfigureVo.setTimeList(timeListMap.get(testSpeedServerConfigureVo.getId()));
            }
            // 英文国际化
            if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
                pageList.stream().filter(testSpeedServerConfigureVo -> {
                    return StringUtils.isNotBlank(testSpeedServerConfigureVo.getFnKey());
                }).forEach(testSpeedServerConfigureVo -> {
                    testSpeedServerConfigureVo.setName(languageConfigService.getMessage(testSpeedServerConfigureVo.getFnKey(), LanguageUnits.getDefaultLocaleEnum()));
                });
            }
        }
        return pageList;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> insert(TestSpeedServerConfigure testSpeedServerConfigure, HttpServletRequest request,Integer userId){
        List<TestSpeedServerConfigureVo> testSpeedServerConfigureVos = testSpeedServerDao.findTestSpeedServerConfigureVoByOrgIdAndIp(testSpeedServerConfigure.getServerIp(),testSpeedServerConfigure.getOrgId());
        if(!CollectionUtils.isEmpty(testSpeedServerConfigureVos)){
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("testspeedServer.existSameOrgIdIp"));
        }
        List<TestSpeedServerConfigureVo> testSpeedServerConfigureVosSameName = testSpeedServerDao.findTestSpeedServerConfigureVoByName(testSpeedServerConfigure.getName());
        if(!CollectionUtils.isEmpty(testSpeedServerConfigureVosSameName)){
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.nameIsNotExist"));
        }
        testSpeedServerConfigure.setCreateTime(new Date());
        testSpeedServerConfigure.setDelFlag(0);
        testSpeedServerConfigure.setCreatorId(userId);
        testSpeedServerConfigure.setServerPort(SERVER_CODE);
        testSpeedServerDao.insert(testSpeedServerConfigure);
        Date date = new Date();
        String serverCode = "" + date.getTime();
        testSpeedServerDao.updateServerCodeById(testSpeedServerConfigure.getId(),serverCode);
        //保存时间段
        if(!CollectionUtils.isEmpty(testSpeedServerConfigure.getTimeList())){
            saveTestspeedServerUsableTime(testSpeedServerConfigure);
        }
        LogContent data = new LogContent();
        data.setId(testSpeedServerConfigure.getId() != null ? String.valueOf(testSpeedServerConfigure.getId()) : "");
        return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 设置服务器code编码
     * @param id
     * @return
     */
    private String getServerCode(Integer id) {
        String code = String.valueOf(id);
        if (id < BaseConstant.FIGURE_10) {
            code = "000" + code;
        } else if (id >= BaseConstant.FIGURE_10 && id < BaseConstant.FIGURE_100) {
            code = "00" + code;
        } else if (id >= BaseConstant.FIGURE_100 && id < BaseConstant.FIGURE_1000) {
            code = "0" + code;
        }
        String date = LocalDate.now().toString().replace("-", "");
        String taskCode = date.concat(code);
        return taskCode;
    }

    /**
     * 保存时间段
     * @param testSpeedServerConfigure
     */
    private void saveTestspeedServerUsableTime(TestSpeedServerConfigure testSpeedServerConfigure) {
        List<String> timeList = testSpeedServerConfigure.getTimeList();
        if (Objects.isNull(timeList)) {
            return;
        }
        for (String taskTime : timeList) {
            String[] time = taskTime.split("-");
            TestspeedServerUsableTime testspeedServerUsableTime = new TestspeedServerUsableTime();
            testspeedServerUsableTime.setTestspeedServerId(testSpeedServerConfigure.getId());
            testspeedServerUsableTime.setStartTime(time[0]);
            testspeedServerUsableTime.setEndTime(time[1]);
            testSpeedServerDao.insertUsableTime(testspeedServerUsableTime);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> update(TestSpeedServerConfigure testSpeedServerConfigure, HttpServletRequest request) {
        TestSpeedServerConfigureVo testSpeedServerConfigureVo = testSpeedServerDao.getDetailById(testSpeedServerConfigure.getId());
        if (null == testSpeedServerConfigureVo) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("testspeedServer.dataIsNotExist"));
        }
        List<TestSpeedServerConfigureVo> testSpeedServerConfigureVos = testSpeedServerDao.findTestSpeedServerConfigureVoByName(testSpeedServerConfigure.getName());
        if(!CollectionUtils.isEmpty(testSpeedServerConfigureVos)){
            testSpeedServerConfigureVos = testSpeedServerConfigureVos.stream().filter(ts->!(String.valueOf(testSpeedServerConfigure.getId())).equals(String.valueOf(ts.getId()))).collect(Collectors.toList());
            if(!CollectionUtils.isEmpty(testSpeedServerConfigureVos)){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("iconmanage.nameIsNotExist"));
            }
        }

        // 更新数据
        testSpeedServerDao.updateByPrimaryKey(testSpeedServerConfigure);
        testSpeedServerDao.deleteByUsableTimeByTestspeedServerId(testSpeedServerConfigure.getId());
        //保存时间段
        if(!CollectionUtils.isEmpty(testSpeedServerConfigure.getTimeList())){
            saveTestspeedServerUsableTime(testSpeedServerConfigure);
        }
        LogContent data = new LogContent();
        data.setId(testSpeedServerConfigure.getId() != null ? String.valueOf(testSpeedServerConfigure.getId()) : "");
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> delete(String idsStr) {
        List<Integer> idsList = Arrays.asList(idsStr.split(",")).stream().map(id -> Integer.parseInt(id)).collect(Collectors.toList());
        TestSpeedServerConfigureVo defaultTestSpeedServerVo = testSpeedServerDao.getDefalutTestSpeedServer();
        if(null != defaultTestSpeedServerVo){
            if(idsList.contains(defaultTestSpeedServerVo.getId())){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("testspeedServer.defaultTestSpeedServerNoDelete"));
            }
        }
        int groupSize = 1000; // 每个组的最大大小1000
        List<List<Integer>> idsGroups = new ArrayList<>();
        if (idsList.size() > groupSize) {
            for (int i = 0; i < idsList.size(); i += groupSize) {
                List<Integer> group = idsList.stream().skip(i).limit(groupSize).collect(Collectors.toList());
                idsGroups.add(group);
            }
            for (List<Integer> ids : idsGroups) {
                testSpeedServerDao.deleteByIds(ids);
                testSpeedServerDao.deleteByUsableTimeByTestspeedServerIds(ids);
            }
        } else {
            testSpeedServerDao.deleteByIds(idsList);
            testSpeedServerDao.deleteByUsableTimeByTestspeedServerIds(idsList);
        }
        LogContent data = new LogContent();
        data.setId(idsStr);
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public TestSpeedServerConfigureVo getTestSpeedServerConfigureVoById(Integer id) {
        TestSpeedServerConfigureVo testSpeedServerConfigureVo = testSpeedServerDao.getDetailById(id);
        if(null != testSpeedServerConfigureVo){
            TestspeedServerUsableTimeVo testspeedServerUsableTimeVo = testSpeedServerDao.getTestspeedServerUsableTimeVoByTestspeedServerId(id);
            if(null != testspeedServerUsableTimeVo){
                testSpeedServerConfigureVo.setTimeList(testspeedServerUsableTimeVo.getTime());
            }
        }
        return testSpeedServerConfigureVo;
    }

    @Override
    public void updateStatus(String ids, Integer status) {
        List<String> idsStr = Arrays.asList(ids.split(","));
        List<Integer> idsInt = idsStr.stream().map(id->Integer.parseInt(id)).collect(Collectors.toList());
        testSpeedServerDao.updateStatus(idsInt,status);
    }

    @Override
    public Result<?> checkTestspeedServerStatus(String ids, Integer status) {
        List<String> idsStr = Arrays.asList(ids.split(","));
        List<Integer> idsInt = idsStr.stream().map(id->Integer.parseInt(id)).collect(Collectors.toList());
        Integer testSpeedServerConfigureVosCount = testSpeedServerDao.countTestSpeedServerNumByIdsAndStatus(idsInt,status);
        if(testSpeedServerConfigureVosCount>0){
            if(0 == status){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("testspeedServer.statusIsSuspend"));
            }else{
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("testspeedServer.statusIsDisabled"));
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }


    @Override
    public SysLogo queryLogo(Object isFirst) {
        SysLogo sysLogo = testSpeedServerDao.queryLogo();
        if (null != sysLogo) {
            sysLogo.setDefaultLanguage(1);
            InternationalizationControl defaultLanguageControl = internationalizationControlService.selectByPrimaryKey("default_language");
            if (null != defaultLanguageControl && StringUtils.isNotBlank(defaultLanguageControl.getValue())) {
                sysLogo.setDefaultLanguage(Integer.parseInt(defaultLanguageControl.getValue()));
            }
        }
        return sysLogo;
    }

    @Override
    public Result<?> checkParam(TestSpeedServerConfigure testSpeedServerConfigure) {
        if (null == testSpeedServerConfigure.getOrgId()) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("testspeedServer.orgIdIsEmpty"));
        }
        if (StringUtils.isNotBlank(testSpeedServerConfigure.getName())) {
            ResultCk result = CheckUtil.checkStringLength(testSpeedServerConfigure.getName(), 50);
            if (!result.isSuccess()) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("testspeedServer.nameExceedsLength").concat(result.getMsg()));
            }
        } else {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("testspeedServer.nameIsEmpty"));
        }
        if (StringUtils.isBlank(testSpeedServerConfigure.getServerIp())) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("testspeedServer.serverIpIsEmpty"));
        }
        if (!checkIp(testSpeedServerConfigure.getServerIp())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCSIA"));
        }
        // 时间段
        List<String> timeList = testSpeedServerConfigure.getTimeList();
        if (!CollectionUtils.isEmpty(timeList)) {
            if (timeList.size() > FIGURE_10) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.O0IAFTTP"));
            }
            List<Integer[]> repeatValue = new LinkedList<>();
            try {
                for (String time : timeList) {
                    if (StringUtils.isBlank(time)) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCTP"));
                    }
                    String[] times = time.split("-");
                    if (times.length != 2) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCTP"));
                    }
                    Integer startTime = Integer.valueOf(times[0]);
                    Integer endTime = Integer.valueOf(times[1]);
                    repeatValue.add(new Integer[]{startTime, endTime});
                }
                int size = repeatValue.size();
                if (size > 1) {
                    boolean timesFlag = false;
                    for (int i = 0; i < size - 1; i++) {
                        Integer[] tempI = repeatValue.get(i);
                        for (int j = i + 1; j < size; j++) {
                            if ((repeatValue.get(j)[1] <= tempI[0] || repeatValue.get(j)[0] >= tempI[1])) {
                                timesFlag = true;
                            } else {
                                timesFlag = false;
                                break;
                            }
                        }
                        if (!timesFlag) {
                            break;
                        }
                    }
                    if (!timesFlag) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCTP"));
                    }
                }
            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCTP"));
            }
        }

        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * ip格式校验
     *
     * @param ip
     * @return
     */
    public boolean checkIp(String ip) {
        return IPCheckUtil.isCorrectIp(ip);
    }

}
