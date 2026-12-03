package com.wdkj.plugs.devicediscover.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.devicediscover.dao.DeviceFactoryDao;
import com.wdkj.plugs.devicediscover.service.IDeviceFactoryService;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.string.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.regex.Pattern;


/**
 * @class: DeviceFactoryServiceImpl
 * @description:
 * @author: penglei
 * @create: 2023-03-07
 **/

@Service
public class DeviceFactoryServiceImpl implements IDeviceFactoryService {
	@Autowired
	private LocaleMessage localeMessage;

    @Autowired
    private DeviceFactoryDao deviceFactoryDao;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @Resource
    private ILanguageConfigService languageConfigService;

    @Override
    public PageList<DeviceFactory> list(Integer pageNo, Integer pageSize, String keyWord) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<DeviceFactory> page = deviceFactoryDao.list(keyWord, pageBounds);
        for (DeviceFactory deviceFactory : page) {
            // 处理设备厂商国际化
            deviceFactory.setName(languageConfigService.getDeviceFactoryMessage(deviceFactory.getId(), LanguageUnits.getDefaultLocaleEnum()));
        }
        return page;
    }

    @Override
    public Result<?> add(DeviceFactory deviceFactory) {

        //数据校验
        String data = validatedData(deviceFactory);
        if (StringUtils.isNotEmpty(data)) {
            return new Result<>(MessageEnum.FAIL, data);
        }
        //数据添加
        deviceFactoryDao.add(deviceFactory);

        return new Result<>(MessageEnum.SUCCESS_ADD, new LogContent(deviceFactory.getName()), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public Result<?> update(DeviceFactory deviceFactory) {

        //根据id查询数据
        DeviceFactory result = deviceFactoryDao.getById(deviceFactory.getId());
        if (result == null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }

        //数据校验
        String data = validatedData(deviceFactory);
        if (StringUtils.isNotEmpty(data)) {
            return new Result<>(MessageEnum.FAIL, data);
        }
        deviceFactoryDao.update(deviceFactory);
        return new Result<>(MessageEnum.SUCCESS_UPDATE, new LogContent(deviceFactory.getName()), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DEVICE_FACTORY)
    public List<DeviceFactory> queryList() {
        return deviceFactoryDao.queryList();
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> delete(String ids) {
        List<Integer> idArr = ListUtils.StringToList(ids);
        int builtInCount = 0; // 内置的数量
        int linkedModelCount = 0; // 关联设备型号的数量
        int linkedDeviceCount = 0; // 关联设备的数量
        int oidCount = 0; // 关联设备的数量
        for (Integer factoryId : idArr) {
            DeviceFactory entity = deviceFactoryDao.getById(factoryId);
            if (entity == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            boolean builtIn = deviceFactoryDao.checkBuiltIn(factoryId);
            if (builtIn){
                builtInCount++;
            }
            int countModel = deviceFactoryDao.getModelById(factoryId);
            linkedModelCount += countModel;

            int countDevice = deviceFactoryDao.getDeviceById(factoryId);
            linkedDeviceCount += countDevice;

            int oidTotal = deviceFactoryDao.getOidById(factoryId);
            oidCount += oidTotal;
        }
        if (builtInCount >0 && linkedModelCount > 0 && linkedDeviceCount > 0){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.BDFAWDMAWDCBD"));
        }else if (builtInCount >0 && linkedModelCount > 0){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.BDFAWDMCBD"));
        }else if (builtInCount >0 && linkedDeviceCount > 0){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.BDFAWDCBD"));
        }else if (linkedModelCount > 0 && linkedDeviceCount > 0){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.DFADMADCBD"));
        }else if (builtInCount >0){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.BDFCBD"));
        }else if (linkedModelCount > 0){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.DFAWDMCBD"));
        }else if (linkedDeviceCount > 0){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.DFAWDCBD"));
        }

        if (oidCount > 0){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.OIDDFAWDCBD"));
        }

        String names = sysAuditLogQueryService.queryNameByIdsArr("device_factory", "name", "id", ids);
        deviceFactoryDao.delete(idArr);
        return new Result<>(MessageEnum.SUCCESS_DETELE, new LogContent(names), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public DeviceFactory getById(Integer id) {
        return deviceFactoryDao.getById(id);
    }

    /**
     * 数据校验
     *
     * @param deviceFactory
     */
    private String validatedData(DeviceFactory deviceFactory) {
        String pattern = ".*[*?!！&￥$%^#,/@\";；:><\\]\\[}{\\-=+_\\\\|》《【】.。，、'？’‘“”~`(（）)].*$";
        //校验名称
        Integer nameNount = deviceFactoryDao.getByNameAndOid(deviceFactory.getName(), null, deviceFactory.getId());
        // 校验类型编码
        Integer codeCount = deviceFactoryDao.getByCode(deviceFactory.getShowCode(), deviceFactory.getId());
        // 校验OID,对比系统中所有的oid，包括设备厂商、设备型号、oid管理
        Integer factoryOidCount = deviceFactoryDao.getFactoryOidByOid(deviceFactory.getOid(), deviceFactory.getId());
        Integer oidOidCount = deviceFactoryDao.getOidOidCountByOid(deviceFactory.getOid(), null);
        Integer modelOidCount = deviceFactoryDao.getModelOidCountByOid(deviceFactory.getOid(), null);

        if (nameNount > 0) {
            return localeMessage.getMessage("deviceDiscover.PETCDM");
        } else if (codeCount > 0) {
            return localeMessage.getMessage("deviceDiscover.PECSC");
        } else if (factoryOidCount > 0 || oidOidCount > 0 || modelOidCount > 0 ) {
            return localeMessage.getMessage("deviceDiscover.PECO");
        }
        String name = CheckParamsUtils.checkString(deviceFactory.getName(), localeMessage.getMessage("deviceDiscover.name"), 30);
        if (StringUtils.isNotEmpty(name)) {
            return name;
        }
//        if (Pattern.matches(pattern, deviceFactory.getName())) {
//            return localeMessage.getMessage("deviceDiscover.PECN");
//        }
//        //校验oid
//        Integer count2 = deviceFactoryDao.getByNameAndOid(null, deviceFactory.getOid(), deviceFactory.getId());
//        if (count2 > 0) {
//            return localeMessage.getMessage("deviceDiscover.PETCO");
//        }
//        String oid = CheckParamsUtils.checkString(deviceFactory.getOid(), "oid", 30);
//        if (StringUtils.isNotEmpty(oid)) {
//            return oid;
//        }
//        if (Pattern.matches(pattern, deviceFactory.getOid())) {
//            return localeMessage.getMessage("deviceDiscover.PETCO");
//        }
        return "";
    }
}
