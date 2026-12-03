package com.wdkj.plugs.lisence.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.dao.IFuncQueryDao;
import com.wdkj.plugs.core.dao.InternationalizationControlDao;
import com.wdkj.plugs.core.dao.LanguageConfigMapper;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Func;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.core.service.IUserQueryService;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.lisence.dao.LisenceMapper;
import com.wdkj.plugs.lisence.service.ILisenceService;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.VUserInterfaceGuidance;
import com.wdkj.plugs.utils.aes.AESUtil;
import com.wdkj.plugs.utils.aes.SystemUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.security.MD5Utils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;


@Service
public class LisenceServiceImpl implements ILisenceService {
    @Autowired
    private LisenceMapper lisenceMapper;

    @Autowired
    private LanguageConfigMapper languageConfigMapper;
    @Resource
    private IDataTableQueryService dataTableQueryService;
    @Autowired
    private InternationalizationControlDao internationalizationControlDao;
    @Autowired
    private InternationalizationControlService internationalizationControlService;

    @Value("${anpm.service.msgserverip:127.0.0.1}")
    private String serverIp;

    /***
     * 升级平台跳转IP,防止外网跳转不通
     */
    @Value("${anpm.service.upgradeserverip:}")
    private String upgradeServerIp;

    @Resource
    private IUserQueryService userQueryService;

    /***
     * 界面引导 显示状态判断（根据菜单的 名称 和 fnkey 来判断）
     * 仪表盘、故障清单、路径拓扑、拨测质差分析、链路质差分析、拨测健康档案、拨测任务管理-新增、拨测任务管理-查看
     */
    private List<String> funsNames = Lists.newArrayList(
            "仪表盘",
            "故障清单",
            "路径拓扑", "拨测质差分析",
            "链路质差分析", "拨测健康档案",
            "拨测任务新建", "拨测任务查询",
            "dashboard.menu",
            "alerts.menu",
            "pathtopo.menu",
            "pathquality.menu",
            "nodequality.menu",
            "pathhealthy.menu",
            "probetask.list.button",
            "probetask.add.button");

    @Resource
    private IFuncQueryDao funcMapper;

    @Override
    public Integer getCount() {
        List<Map<String, Object>> countSNMP = lisenceMapper.getCountSNMP();
        // 2025年4月21日10:20:44 v4.7.3版本修改需求 License控制，拨测任务由IP改为任务
        List<Map<String, Object>> countDialConfig = lisenceMapper.getCountDialConfig();
        int snmpCount = countSNMP.size();
        int dialCount = countDialConfig.size();

        return snmpCount + dialCount;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void save(LisencePo bean) throws Exception {

        //如果数据库存在lisence数据，则只要更新即可
        LisencePo license = lisenceMapper.getLicense();
        if (license == null) {//新增
            lisenceMapper.save(bean);
        } else {//更新
            bean.setId(license.getId());
            lisenceMapper.update(bean);
        }
    }

    @Override
    public LisencePo getLisence() {
        return lisenceMapper.getLicense();
    }

    @Override
    public Result<?> getLisenceMap() {
        Map<String, String> map = new HashMap<>(12);
        LisencePo license = lisenceMapper.getLicense();
        String total = "";
        String endDate = "";
        String buyDate = "";
        String serialNumber = "";
        Integer useNum = getCount();//已使用数量
        Integer addNum = 0;
        Long endDateLong = null;
        if (license == null) {
            map.put("count", "0");//lisence数量
            map.put("endDate", "--");//到期时间
            map.put("buyDate", "--");//购买日期
            map.put("serialNumber", MD5Utils.encrypt(SystemUtil.getCpuId()));//序列号
            map.put("addNum", "0");//当前剩余
            map.put("errorMsg", "");
            map.put("serverIp", serverIp);
            map.put("upgradeServerIp", upgradeServerIp());
            return new Result<>(MessageEnum.SUCCESS, map);//请上传lisence文件
        } else {
            total = StringUtils.isNotBlank(license.getContent()) ? getDecryptValue(license.getContent()) : "";
            if (StringUtils.isNotBlank(license.getEndDate())) {
                endDateLong = Long.parseLong(getDecryptValue(license.getEndDate())) * 1000;
                endDate = DateUtil.timeToStr(endDateLong);
            }
            if (StringUtils.isNotBlank(license.getBuyDate())) {
                buyDate = DateUtil.timeToStr(Long.parseLong(getDecryptValue(license.getBuyDate())) * 1000);
            } else {
                buyDate = "--";
            }
            serialNumber = license.getSerialnumber();
            if (StringUtils.isNotBlank(total)) {
                addNum = Integer.parseInt(total) - useNum;
                addNum = addNum < 0 ? 0 : addNum;
            }
        }
        map.put("count", total.toString());//lisence数量
        map.put("endDate", endDate);//到期时间
        map.put("buyDate", buyDate);//购买日期
        map.put("serialNumber", serialNumber);//序列号
        map.put("addNum", addNum.toString());//当前剩余
        map.put("errorMsg", "");
        map.put("serverIp", serverIp);
        map.put("upgradeServerIp", upgradeServerIp());
        map.put("showDate", "");//到期时间
        Date nowDate = new Date();
        if (StringUtils.isNotBlank(endDate)) {
            Date endTime = DateUtil.str2DateTime(endDate, "yyyy-MM-dd HH:mm:ss");
            if (nowDate.getTime() > endTime.getTime()) {
                map.put("errorMsg", MessageEnum.LICENSE_TIME_EXPIRE.lable());
            } else {
                if (addNum <= 0) {
                    map.put("errorMsg", MessageEnum.LICENSE_NUM_ERROR.lable());
                }
            }
        } else {
            map.put("endDate", "--");//到期时间
        }
        if (license != null) {
            //说明：endDate=实际有效期,showDate=签订有效期,逻辑:1 License实际有效期<=签订有效期，界面显示签订有效期,2 License实际有效期>签订有效期，或，签订有效期为空，界面显示License实际有效期
            if (StringUtils.isNotBlank(license.getShowDate())) {
                try {
                    Long showDateLong = DateUtil.dateToStampTwo(license.getShowDate()) * 1000;
                    if (showDateLong >= endDateLong) {
                        map.put("showDate", DateUtil.timeToStr(showDateLong));//到期时间
                    }
                } catch (Exception e) {

                }
            }
        }
        return new Result<>(MessageEnum.SUCCESS, map);
    }

    private String upgradeServerIp() {
        if (StringUtils.isBlank(upgradeServerIp)) {
            return serverIp;
        }
        return upgradeServerIp;
    }

    //验证
    @Override
    public Result<?> check() {
        Result<?> result = getLisenceMap();
        if (result.getCode() != MessageEnum.SUCCESS.code()) {
            return result;
        }
        @SuppressWarnings("unchecked")
        Map<String, String> lisence = (Map<String, String>) result.getData();
        if (BARRE.equals(lisence.get(END_DATE)) && BARRE.equals(lisence.get(BUY_DATE))) {
            return new Result<>(MessageEnum.NO_LICENSE_ERROR);
        }
        Date nowDate = new Date();
        Date endDate = DateUtil.str2DateTime(lisence.get("endDate"), "yyyy-MM-dd HH:mm:ss");
        Date buyDate = DateUtil.str2DateTime(lisence.get("buyDate"), "yyyy-MM-dd HH:mm:ss");

        // 计算buydate和enddate之间的天数，和XX对比，
        // 定时任务 零点计1 XX
        Integer lisenceDay = lisenceMapper.getLisenceDay(lisence.get("buyDate"));
        Integer daysBetween = Math.toIntExact((endDate.getTime() - buyDate.getTime()) / 86400000L);
        if (nowDate.getTime() > endDate.getTime()) {
            return new Result<>(MessageEnum.LICENSE_TIME_EXPIRE, MessageEnum.LICENSE_TIME_EXPIRE.lable());//lisence已到期，请上传更新
        }
        if (daysBetween < lisenceDay) {
            return new Result<>(MessageEnum.LICENSE_TIME_EXPIRE, MessageEnum.LICENSE_TIME_EXPIRE.lable());//lisence已到期，请上传更新
        }
        Integer addNum = Integer.parseInt(lisence.get("addNum"));//剩余数量
        if (addNum <= 0) {
            return new Result<>(MessageEnum.LICENSE_NUM_ERROR, MessageEnum.LICENSE_NUM_ERROR.lable());//lisence的剩余数量为0，请上传更新
        }
        return new Result<>(MessageEnum.SUCCESS, lisence);
    }

    @Override
    public SysLogo queryLogo(Object isFirst) {
        SysLogo sysLogo = lisenceMapper.queryLogo();
        if (!ObjectUtils.isEmpty(isFirst)) {
            // 第一次进，初始化数据库默认语言环境
            String value = internationalizationControlDao.selectByPrimaryKey("default_language").getValue();
            // 1-英文 0-中文
            if ("1".equals(value)) {
                LocaleContextHolder.setLocale(new Locale("en"));
            } else if ("0".equals(value)) {
                LocaleContextHolder.setLocale(new Locale("zh"));
            }
        }
        Integer language = LanguageUnits.getDefaultLocaleEnum().getCode();
        LanguageConfigPO languageConfigPO = languageConfigMapper.selectByLanguageKey(sysLogo.getId() + "", language);
        if (null != languageConfigPO && !ObjectUtils.isEmpty(languageConfigPO.getValue())) {
            sysLogo.setName(languageConfigPO.getValue());
        }
        // 是否屏蔽帮助手册
        InternationalizationControl blockHelpManual = internationalizationControlDao.selectByPrimaryKey("block_help_manual");
        if (blockHelpManual != null) {
            sysLogo.setBlockHelpManual(Integer.parseInt(blockHelpManual.getValue()));
        }
        // 系统主题参数
        InternationalizationControl defaultThemeColor = internationalizationControlDao.selectByPrimaryKey("default_theme_color");
        if (defaultThemeColor != null) {
            sysLogo.setDefaultThemeColor(blockHelpManual.getValue());
        }
        if (null != sysLogo) {
            sysLogo.setDefaultLanguage(1);
            List<DataTable> dataTableList = dataTableQueryService.findDataListByKey("defaultLanguageSelect");
            InternationalizationControl defaultLanguageControl = internationalizationControlService.selectByPrimaryKey("default_language");
            InternationalizationControl verificationIdCardFormatControl = internationalizationControlService.selectByPrimaryKey("verification_id_card_format");
            InternationalizationControl realNameAuthenticationControl = internationalizationControlService.selectByPrimaryKey("real_name_authentication");
            // 默认版本颜色
            InternationalizationControl defaultCurrentSkinControl = internationalizationControlService.selectByPrimaryKey("default_current_skin");
            if (null != dataTableList && dataTableList.size() > 0) {
                List<SysDataTable> sysDataTableList = new ArrayList<>();
                for (DataTable dataTable : dataTableList) {
                    SysDataTable sysDataTable = new SysDataTable();
                    sysDataTable.setLable(dataTable.getLable());
                    sysDataTable.setValue(dataTable.getValue());
                    sysDataTableList.add(sysDataTable);
                }
                sysLogo.setDefaultLanguageList(sysDataTableList);
                if (null != defaultLanguageControl && StringUtils.isNotBlank(defaultLanguageControl.getValue())) {
                    sysLogo.setDefaultLanguage(Integer.parseInt(defaultLanguageControl.getValue()));
                }
            }

            if (null != defaultCurrentSkinControl && StringUtils.isNotBlank(defaultCurrentSkinControl.getValue())) {
                sysLogo.setDefaultCurrentSkin(Integer.parseInt(defaultCurrentSkinControl.getValue()));
            }

            if (null != verificationIdCardFormatControl && StringUtils.isNotBlank(verificationIdCardFormatControl.getValue())) {
                sysLogo.setVerificationIdCardFormat(Integer.parseInt(verificationIdCardFormatControl.getValue()));
            }
            if (null != realNameAuthenticationControl && StringUtils.isNotBlank(realNameAuthenticationControl.getEnabled())) {
                sysLogo.setRealNameAuthentication(Integer.parseInt(realNameAuthenticationControl.getEnabled()));
            }

            // 2 只有 移民局 才会返回2 这个参数，方便前端 修改主题颜色值
            if(StringUtils.isNotBlank(sysLogo.getDefaultThemeColor())){
                sysLogo.setDefaultCurrentSkin(2);
            }

        }
        return sysLogo;
    }

    @Override
    public Result<VUserInterfaceGuidance> queryInterfaceGuidance(User user) {
        boolean isAdminAccount = Constants.ADMIN_ACCOUNT.equals(user.getUserName());
        List<Func> funcs = null;
        if (isAdminAccount) {
            funcs = funcMapper.queryLoginFunAll();
            if (!CollectionUtils.isEmpty(funcs)) {
                funcs = funcs.stream().filter(func -> {
                    return Objects.nonNull(func.getChecked()) && StatusEnum.STATUS1.code() == func.getChecked();
                }).collect(Collectors.toList());
            }
        } else {
            funcs = funcMapper.queryLoginFunByRoleId(user.getRoleIds(), null);
        }
        if (CollectionUtils.isEmpty(funcs)) {
            return new Result<>(MessageEnum.FAIL);
        }
        // （故障清单、路径拓扑、拨测质差分析、链路质差分析、拨测健康档案、拨测任务管理-新增、拨测任务管理-查看） 就返回true，否侧就返回false
        //
        Map<String, Integer> countMap = new HashMap<>();
        funcs.stream().forEach(func -> {
            String fnKey = StringUtils.defaultIfBlank(func.getFnKey(), "");
            if (StringUtils.isNotBlank(fnKey) && funsNames.contains(fnKey)) {
                // 因为 故障清单 有两个菜单 ， 只能取 360 这个菜单
                if ("alerts.menu".equals(fnKey)) {
                    if (func.getFnId() == 360) {
                        countMap.putIfAbsent(func.getFnKey(), 1);
                    }
                } else {
                    countMap.putIfAbsent(func.getFnKey(), 1);
                }
            }

        });
        Integer firstLogin = FIGURE_0;
        User user1 = userQueryService.findByUserId(user.getId());
        if (Objects.nonNull(user1)) {
            Integer firstLoginShowGuide = user1.getFirstLoginShowGuide();
            if (Objects.isNull(firstLoginShowGuide)) {
                firstLogin = FIGURE_1;
            } else {
                firstLogin = firstLoginShowGuide;
            }
        }

        VUserInterfaceGuidance interfaceGuidance = new VUserInterfaceGuidance();
        interfaceGuidance.setFirstLogin(FIGURE_1 == firstLogin ? 1 : 0);
        interfaceGuidance.setShowInterfaceGuidance(countMap.size() >= 8 ? 1 : 0);
        return new Result<>(MessageEnum.SUCCESS, interfaceGuidance);
    }

    @Override
    public void saveLogo(SysLogo sysLogo) {
        lisenceMapper.saveLogo(sysLogo);
    }

    @Override
    public void updateLogo(SysLogo sysLogo) {
        lisenceMapper.updateLogo(sysLogo);
    }

    @Override
    public void deleteLogoById(Integer id) {
        lisenceMapper.deleteLogoById(id);
    }

    @Override
    public DataTable querySystemParam(String anpmVersion) {
        return lisenceMapper.querySystemParam(anpmVersion);
    }

    //解密
    private static String getDecryptValue(String name) {
        return AESUtil.decrypt(name, AESUtil.enc_pwd);
    }

}
