package com.wdkj.plugs.devicediscover.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.devicediscover.dao.DeviceFactoryDao;
import com.wdkj.plugs.devicediscover.dao.DeviceModelDao;
import com.wdkj.plugs.devicediscover.dao.DeviceTypeDao;
import com.wdkj.plugs.devicediscover.service.IDeviceModelService;
import com.wdkj.plugs.model.bo.DeviceModelQuery;
import com.wdkj.plugs.model.po.SnmpOid;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceModel;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.model.vo.DeviceModelVo;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.string.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;


/**
 * @class: DeviceModelServiceImpl
 * @description:
 * @author: penglei
 * @create: 2023-03-07
 **/

@Service
public class DeviceModelServiceImpl implements IDeviceModelService {
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private DeviceModelDao deviceModelDao;
    @Autowired
    private DeviceFactoryDao deviceFactoryDao;
    @Autowired
    private DeviceTypeDao deviceTypeDao;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @Resource
    private ILanguageConfigService languageConfigService;

    @Override
    public PageList<DeviceModelVo> list(DeviceModelQuery deviceModelQuery) {
        PageBounds pageBounds = new PageBounds(deviceModelQuery.getPageNo(), deviceModelQuery.getPageSize());
        PageList<DeviceModelVo> list = deviceModelDao.list(deviceModelQuery, pageBounds);
        for (DeviceModelVo deviceModelVo : list) {
            // 处理设备型号国际化
            deviceModelVo.setDeviceFactoryName(languageConfigService.getDeviceFactoryMessage(deviceModelVo.getDeviceFactory(), LanguageUnits.getDefaultLocaleEnum()));
            deviceModelVo.setDeviceTypeName(languageConfigService.getDeviceTypeMessage(deviceModelVo.getDeviceType(), LanguageUnits.getDefaultLocaleEnum()));
        }
        return list;
    }

    @Override
    public Result<?> add(DeviceModel deviceModel) {

        // 数据校验
        String data = validatedData(deviceModel);
        if (StringUtils.isNotEmpty(data)) {
            return new Result<>(MessageEnum.FAIL, data);
        }
        // 手动添加的设备型号，使用 name字段保存到showCode
        deviceModel.setShowCode(deviceModel.getName());
        deviceModel.setCode(deviceModel.getName());
        /*deviceModel.setCode("default");*/
        deviceModel.setBuiltin(0);
        // 数据添加
        deviceModelDao.add(deviceModel);

        return new Result<>(MessageEnum.SUCCESS_ADD, new LogContent(deviceModel.getName()), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> update(DeviceModel deviceModel) {

        //根据id查询数据
        DeviceModelVo result = deviceModelDao.getById(deviceModel.getId());
        if (result == null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }

        //数据校验
        String data = validatedData(deviceModel);
        if (StringUtils.isNotEmpty(data)) {
            return new Result<>(MessageEnum.FAIL, data);
        }
        // 编辑手动添加的设备型号，使用 name字段保存到showCode
        deviceModel.setShowCode(deviceModel.getName());
        if(null != result.getBuiltin() && StatusEnum.STATUS0.code() == result.getBuiltin()){
            deviceModel.setCode(deviceModel.getName());
        }
        deviceModelDao.update(deviceModel);
        deviceModelDao.updateDevice(deviceModel);
        List<SnmpOid> snmpOids = deviceModelDao.getOidByModelId(deviceModel.getId());
        if (!CollectionUtils.isEmpty(snmpOids)) {
            for (SnmpOid snmpOid : snmpOids) {
                String modelIds = snmpOid.getModelIds();
                if (org.apache.commons.lang3.StringUtils.isBlank(modelIds)) {
                    continue;
                }
                List<String> modelList = new ArrayList<>(30);
                List<String> models = ListUtils.StringToListStr(snmpOid.getModel());
                List<Integer> ids = ListUtils.StringToList(modelIds);
                for (int i = 0; i < ids.size(); i++) {
                    Integer id = ids.get(i);
                    if (Objects.equals(deviceModel.getId(), id)) {
                        modelList.add(deviceModel.getShowCode());
                    } else {
                        modelList.add(models.get(i));
                    }
                }
                if(!CollectionUtils.isEmpty(modelList)){
                    String modelStr = org.apache.commons.lang3.StringUtils.join(modelList, ",");
                    deviceModelDao.updateOid(snmpOid.getId(), modelStr);
                }
            }
        }

        return new Result<>(MessageEnum.SUCCESS_UPDATE, new LogContent(deviceModel.getName()), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public Integer getByParam(Integer deviceType, Integer deviceFactory) {
        return deviceModelDao.getByParam(deviceType, deviceFactory);
    }

    @Override
    public List<DeviceModel> queryList(DeviceModelQuery deviceModelQuery) {
        return deviceModelDao.queryList(deviceModelQuery);
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> delete(String ids) {
        List<Integer> idArr = ListUtils.StringToList(ids);
        int builtInCount = 0; // 内置的数量
        int linkedCount = 0; // 关联设备的数量
        int oidCount = 0; // 关联oid的数量
        for (Integer devModelId : idArr) {
            DeviceModelVo entity = deviceModelDao.getById(devModelId);
            if (entity == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            // 是否是系统内置型号
            boolean builtIn = deviceModelDao.checkBuiltIn(devModelId);
            if (builtIn) {
                builtInCount++;
            }
            // 是否于设备有关联（现在通过设备类型、设备厂商、设备型号编码来判定）
            int count = deviceModelDao.getByCode(entity.getDeviceType(), entity.getDeviceFactory(), entity.getShowCode());
            linkedCount += count;

            // 是否关联 oid 信息表
            Integer oidTotal = deviceModelDao.getOidById(entity.getId());
            if (oidTotal > 0) {
                oidCount += oidTotal;
            }
        }

        if (linkedCount > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.BDCBD"));
        }

        if (builtInCount > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.BIDTCBD"));
        }

        if (linkedCount > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.AAWDCBD"));
        }

        if (oidCount > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.OIDAAWDCBD"));
        }

        String names = sysAuditLogQueryService.queryNameByIdsArr("device_model", "name", "id", ids);
        deviceModelDao.delete(idArr);
        return new Result<>(MessageEnum.SUCCESS_DETELE, new LogContent(names), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public DeviceModelVo getById(Integer id) {
        return deviceModelDao.getById(id);
    }

    /**
     * 数据校验
     *
     * @param deviceModel
     */
    private String validatedData(DeviceModel deviceModel) {
        String pattern = ".*[*?!！&￥$%^#,/@\";；:><\\]\\[}{\\=+_\\\\|》《【】.。，、'？’‘“”~`(（）)].*$";
        // 校验名称（同设备厂商下不允许添加相同型号）
        Integer count = deviceModelDao.getByfactoryAndModel(deviceModel.getDeviceFactory(), deviceModel.getName(), deviceModel.getId());
        if (count > 0) {
            return localeMessage.getMessage("deviceDiscover.SMHSM");
        }
        // 验证设备厂商
        if (deviceModel.getDeviceFactory() == null) {
            return localeMessage.getMessage("deviceDiscover.DFDE");
        }
        if (deviceModel.getDeviceFactory() < 0) {
            return localeMessage.getMessage("deviceDiscover.DFDE");
        }
        DeviceFactory deviceFactory = deviceFactoryDao.getById(deviceModel.getDeviceFactory());
        if (deviceFactory == null) {
            return localeMessage.getMessage("deviceDiscover.DFDE");
        }
        // 验证设备类型
        if (deviceModel.getDeviceType() == null) {
            return localeMessage.getMessage("deviceDiscover.DYDE");
        }
        if (deviceModel.getDeviceType() < 0) {
            return localeMessage.getMessage("deviceDiscover.DYDE");
        }
        DeviceType devicetype = deviceTypeDao.getById(deviceModel.getDeviceType());
        if (devicetype == null) {
            return localeMessage.getMessage("deviceDiscover.DYDE");
        }

        //校验oid
        // 校验OID,对比系统中所有的oid，包括设备厂商、设备型号、oid管理
        Integer factoryOidCount = deviceFactoryDao.getFactoryOidByOid(deviceModel.getOid(), null);
        Integer oidOidCount = deviceFactoryDao.getOidOidCountByOid(deviceModel.getOid(), null);
        Integer modelOidCount = deviceFactoryDao.getModelOidCountByOid(deviceModel.getOid(), deviceModel.getId());
//        Integer count2 = deviceModelDao.getByNameAndOid(null,deviceModel.getOid(),deviceModel.getId());
        if (factoryOidCount > 0 || oidOidCount > 0 || modelOidCount > 0) {
            return localeMessage.getMessage("deviceDiscover.PETCO");
        }
        String oid = CheckParamsUtils.checkString(deviceModel.getOid(), "oid", 30);
        if (StringUtils.isNotEmpty(oid)) {
            return oid;
        }
        return "";
    }

    @Override
    public VExcel readExcel(MultipartFile file, HttpServletRequest request) throws Exception {

        InputStream inputStream = file.getInputStream();
        //解析excel数据
        List<List<Object>> excelList = ExcelUtils.readXlsxFirstSheet(inputStream);
        //获取表头
        List<Object> title = excelList.get(1);
        //移除表头
        excelList.remove(0);
        excelList.remove(0);

        //补全空数据
//        excelList = makeUp(title, excelList);
        User user = Context.getCurrentUser(request);
        //数据校验与封装
        return verificationAndEncapsulation(title, excelList);

    }

    /**
     * 具体逻辑处理
     *
     * @param excelList
     */
    private VExcel verificationAndEncapsulation(List<Object> title, List<List<Object>> excelList) {

        VExcel excelPojo = new VExcel();
        for (int i = 0; i < excelList.size(); i++) {

            List<Object> list = excelList.get(i);
            String factory = String.valueOf(list.get(2));
            String type = String.valueOf(list.get(5));
            String model = String.valueOf(list.get(6));
            String oid = String.valueOf(list.get(8));
            if ("Router,Routers,Switch".contains(type)) {
                DeviceModel m = new DeviceModel();
                m.setName(model);
                m.setCode("default");
                m.setOid(oid);
                m.setShowCode(model);
                if ("Switch".equals(type)) {
                    m.setDeviceType(2);
                } else if ("Router,Routers".contains(type)) {
                    m.setDeviceType(3);
                }
                if ("Cisco".equals(factory)) {
                    m.setDeviceFactory(1);
                } else if ("Huawei".equals(factory)) {
                    m.setDeviceFactory(2);
                } else if ("H3C".equals(factory)) {
                    m.setDeviceFactory(3);
                } else if ("Ruijie".equals(factory)) {
                    m.setDeviceFactory(4);
                }
                deviceModelDao.add(m);
            }
        }
        return excelPojo;
    }
}
