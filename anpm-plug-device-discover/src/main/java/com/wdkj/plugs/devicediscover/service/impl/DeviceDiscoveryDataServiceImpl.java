package com.wdkj.plugs.devicediscover.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.devicediscover.dao.DeviceDiscoveryDataDao;
import com.wdkj.plugs.devicediscover.service.DeviceDiscoveryDataService;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.po.device.DeviceDiscoveryData;
import com.wdkj.plugs.model.po.device.DiscoveryDataQuery;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @class: DeviceDiscoveryDataServiceImpl
 * @description:
 * @author: lh
 * @create: 2023-02-22 14:34
 **/

@Service
public class DeviceDiscoveryDataServiceImpl implements DeviceDiscoveryDataService {

    @Autowired
    private DeviceDiscoveryDataDao discoveryDataDao;


    @Override
    public PageList<DeviceDiscoveryData> list(DiscoveryDataQuery vo, List<Integer> orgIds) {
        PageBounds pageBounds = new PageBounds(vo.getPageNo(), vo.getPageSize());
        PageList<DeviceDiscoveryData> list = discoveryDataDao.list(vo, orgIds, pageBounds);
        for (DeviceDiscoveryData deviceDiscoveryData : list) {
            String failInfo = deviceDiscoveryData.getFailInfo();
            if (StringUtils.isNotBlank(failInfo)) {
                String[] failInfoStrs = org.apache.commons.lang3.StringUtils.split(failInfo, BaseConstant.TAB_KEY);
                if (Objects.nonNull(failInfoStrs) && failInfoStrs.length > 0) {
                    StringBuffer buffer = new StringBuffer();
                    for (String der : failInfoStrs) {
                        String message = EnumTypeHandleUtils.getMessage(der.trim());
                        buffer.append(message);
                        LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
                        if (LanguageEnum.ENGLISH.equals(localeEnum)) {
                            buffer.append(" ");
                        }
                    }
                    deviceDiscoveryData.setFailInfo(buffer.toString());
                } else {
                    deviceDiscoveryData.setFailInfo(EnumTypeHandleUtils.getMessage(failInfo));
                }
            }
        }
        return list;
    }

    @Override
    public DeviceDiscoveryData getById(Integer id) {

        return discoveryDataDao.getById(id);
    }

    @Override
    public int delete(Integer... ids) {
        return discoveryDataDao.delete(ids);
    }

    @Override
    public int updateDeviceType(Integer id, Integer deviceType) {

        if (id == null) {
            throw new ParamException(EnumTypeHandleUtils.getMessage("backup.PleaseEnterId"));
        }

        if (deviceType == null) {
            throw new ParamException(EnumTypeHandleUtils.getMessage("deviceDiscover.PEDT"));
        }

        return discoveryDataDao.updateDeviceType(id, deviceType);
    }

    @Override
    public List<Map<String, Object>> getByDevRuleList(List<Integer> orgIds) {
        return discoveryDataDao.getByDevRuleList(orgIds);
    }
}
