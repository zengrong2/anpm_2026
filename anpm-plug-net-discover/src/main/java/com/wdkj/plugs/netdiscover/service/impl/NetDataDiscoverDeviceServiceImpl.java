package com.wdkj.plugs.netdiscover.service.impl;

import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.model.po.NetDataDiscover;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.netdiscover.dao.mysql.NetDataDiscoverDao;
import com.wdkj.plugs.netdiscover.service.INetDataDiscoverDeviceService;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/5/21
 * 描述：
 */
@Service
public class NetDataDiscoverDeviceServiceImpl implements INetDataDiscoverDeviceService {

    private static Logger logger = LoggerFactory.getLogger(NetDataDiscoverDeviceServiceImpl.class);

    @Resource
    private IDataTableQueryService dataTableQueryService;

    @Resource
    private NetDataDiscoverDao netDataDiscoverDao;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DeviceType saveNetDeviceType(NetDataDiscover netDataDiscover) {

        String addDestTypeName = netDataDiscover.getDeviceTypeStr();
        if (StringUtils.isBlank(addDestTypeName)) {
            // 不添加自定义目标类型，直接返回
            return null;
        }
        DeviceType deviceType = null;
        // 是否需要插入到数据库中
        Boolean newAddState = false;
        // 添加类型入库操作
        synchronized (this) {
            Integer id = null;
            // 是否存在，存在就直接取值就行了
            List<DataTable> list = dataTableQueryService.findDeviceTypeList();
            if (CollectionUtils.isEmpty(list)) {
                list = new ArrayList<>();
            }
            DataTable table = list.stream().filter(dt -> {
                return Objects.equals(dt.getLable(), addDestTypeName);
            }).findFirst().orElse(null);

            if (Objects.nonNull(table)) {
                id = table.getId();
                newAddState = false;
            } else {
                newAddState = true;
            }
            deviceType = new DeviceType();
            deviceType.setRemarks(addDestTypeName);
            deviceType.setName(addDestTypeName);
            deviceType.setBuiltin(0);
            deviceType.setShowCode("OT");
            deviceType.setId(id);
        }
        if (deviceType == null) {
            logger.error("保存自定义设备类型失败 , 生成对象为空");
            throw new RuntimeException(MessageEnum.FAIL.lable());
        }
        if (newAddState) {
            netDataDiscoverDao.insertNetDeviceType(deviceType);
        }
        return deviceType;
    }

}
