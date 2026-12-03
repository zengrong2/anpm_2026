package com.wdkj.plugs.devicediscover.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.devicediscover.dao.DeviceTypeDao;
import com.wdkj.plugs.devicediscover.service.IDeviceTypeService;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.string.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Objects;


/**
 * @class: DeviceTypeServiceImpl
 * @description:
 * @author: penglei
 * @create: 2023-03-07
 **/

@Service
public class DeviceTypeServiceImpl implements IDeviceTypeService {
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private DeviceTypeDao deviceTypeDao;

    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @Resource
    private ILanguageConfigService languageConfigService;

    @Override
    public PageList<DeviceType> list(Integer pageNo, Integer pageSize, String name) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<DeviceType> page = deviceTypeDao.list(name, pageBounds);
        for (DeviceType deviceType : page) {
            if (Objects.nonNull(deviceType.getBuiltin()) && deviceType.getBuiltin() == StatusEnum.STATUS1.code()) {
                String deviceTypeName = deviceType.getName();
                // 处理设备类型国际化
                deviceType.setName(languageConfigService.getDeviceTypeMessage(deviceType.getId(), LanguageUnits.getDefaultLocaleEnum()));
                if (Objects.equals(deviceTypeName, deviceType.getRemarks())) {
                    deviceType.setRemarks(deviceType.getName());
                }
            }
        }
        return page;
    }

    @Override
    public Result<?> add(DeviceType deviceType) {

        //数据校验
        String data = validatedData(deviceType);
        if (StringUtils.isNotEmpty(data)) {
            return new Result<>(MessageEnum.FAIL, data);
        }
        //数据添加
        deviceTypeDao.add(deviceType);

        return new Result<>(MessageEnum.SUCCESS_ADD, new LogContent(deviceType.getName()), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public Result<?> update(DeviceType deviceType) {

        //根据id查询数据
        DeviceType result = deviceTypeDao.getById(deviceType.getId());
        if (result == null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }

        //数据校验
        String data = validatedData(deviceType);
        if (StringUtils.isNotEmpty(data)) {
            return new Result<>(MessageEnum.FAIL, data);
        }
        deviceTypeDao.update(deviceType);
        return new Result<>(MessageEnum.SUCCESS_UPDATE, new LogContent(deviceType.getName()), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DEVICE_TYPE)
    public List<DeviceType> queryList() {
        return deviceTypeDao.queryList();
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> delete(String ids) {
        List<Integer> idArr = ListUtils.StringToList(ids);
        // 内置的数量
        int builtInCount = 0;
        // 关联设备型号的数量
        int linkedModelCount = 0;
        // 关联设备的数量
        int linkedDeviceCount = 0;
        for (Integer devTypeId : idArr) {
            DeviceType entity = deviceTypeDao.getById(devTypeId);
            if (entity == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            // 先判断是否是系统内置，在判断是否有关联（设备型号/设备管理），且两种情况都不允许删除
            // 是否是系统内置类型
            boolean builtIn = deviceTypeDao.checkBuiltIn(devTypeId);
            if (builtIn) {
                builtInCount++;
            }

            int countModel = deviceTypeDao.getModelById(devTypeId);
            linkedModelCount += countModel;

            int countDevice = deviceTypeDao.getDeviceById(devTypeId);
            linkedDeviceCount += countDevice;
        }

        if (builtInCount > 0 && linkedModelCount > 0 && linkedDeviceCount > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.BDTAWDMAWDCBD"));
        } else if (builtInCount > 0 && linkedModelCount > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.BDTAWDMCBD"));
        } else if (builtInCount > 0 && linkedDeviceCount > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.BDTAWDCBD"));
        } else if (linkedModelCount > 0 && linkedDeviceCount > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.DTADMADCBD"));
        } else if (builtInCount > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.BDTCBD"));
        } else if (linkedModelCount > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.DTAWDMCBD"));
        } else if (linkedDeviceCount > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.DTAWDCBD"));
        }
        // 关联拨测任务，不能删除
        int count = deviceTypeDao.querySysDialConfigDestType(idArr);
        if (count > 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.DialConfigTask"));
        }
        String names = sysAuditLogQueryService.queryNameByIdsArr("device_type", "name", "id", ids);
        deviceTypeDao.delete(idArr.toArray(new Integer[]{}));
        return new Result<>(MessageEnum.SUCCESS_DETELE, new LogContent(names), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public DeviceType getById(Integer id) {
        return deviceTypeDao.getById(id);
    }

    /**
     * 数据校验
     *
     * @param deviceType
     */
    private String validatedData(DeviceType deviceType) {
        // 校验名称
        Integer nameCount = deviceTypeDao.getByName(deviceType.getName(), deviceType.getId());
        if (nameCount > 0) {
            return localeMessage.getMessage("deviceDiscover.PECN");
        }
        // 校验类型编码(OT 很特殊，OT就不判断重复)
        if (org.apache.commons.lang3.StringUtils.equalsIgnoreCase("OT", deviceType.getShowCode())) {
            if (deviceType.getId() != null) {
                return "";
            }
        }
        Integer codeCount = deviceTypeDao.getByCode(deviceType.getShowCode(), deviceType.getId());
        if (codeCount > 0) {
            return localeMessage.getMessage("deviceDiscover.PECSC");
        }

        return "";
    }

}
