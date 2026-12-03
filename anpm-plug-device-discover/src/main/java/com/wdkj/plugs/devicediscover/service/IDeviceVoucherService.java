package com.wdkj.plugs.devicediscover.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.po.RpingTask;
import com.wdkj.plugs.model.po.device.DeviceVoucher;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.model.vo.VRpingExcel;
import com.wdkj.plugs.model.vo.VVoucherExcel;
import org.springframework.web.multipart.MultipartFile;


import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * @class: IDeviceVoucherService
 * @description:
 * @author: lh
 * @create: 2023-02-20 10:39
 **/

public interface IDeviceVoucherService {


    /**
     * 新增
     * @param voucher
     * @return
     * @throws Exception
     */
    int add(DeviceVoucher voucher);

    /**
     * 删除
     * @param ids
     * @return
     */
    int delete(Integer[] ids);

    /**
     * 根据id获取数据
     * @param id
     * @return
     */
    DeviceVoucher getById(Integer id);

    /**
     * 分页查询
     * @param pageNo
     * @param pageSize
     * @param name
     * @return
     */
    PageList<DeviceVoucher> list(Integer pageNo, Integer pageSize, String name,List<Integer> orgIds,Integer voucherType);

    /**
     * 修改
     * @param voucher
     * @return
     */
    int update(DeviceVoucher voucher);

    /**
     * 查询凭证键值对
     * @return
     */
    List<Map<String, String>> getVoucher(List<Integer> orgIds);

    /**
     * 查询凭证键值对
     * @return
     */
    List<Map<String, String>> getVoucherByType(List<Integer> orgIds,Integer voucherType);

    /**
     * 凭证任务导出Excel文件
     */
   void exportByTemplate(List<DeviceVoucher> voucherList);


    /**
     * 下载模板文件
     */
    void download(HttpServletResponse response) throws IOException;

    /**
     * 读取excel文件
     */
    VVoucherExcel readExcel(MultipartFile file, HttpServletRequest request) throws Exception;

    /**
     * 保存excel正确数据
     */
    void excelSave(List<DeviceVoucher> excleList, HttpServletRequest request, User user) throws Exception;

    /**
     * 异常数据导出
     */
    void repeatExcelExport(HttpServletResponse res, String jsonStr);

}
