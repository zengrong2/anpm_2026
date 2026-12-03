package com.wdkj.plugs.snmptask.service;


import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.po.RpingTask;
import com.wdkj.plugs.model.po.RpingTaskImportDataRecordPO;
import com.wdkj.plugs.model.vo.VRpingExcel;
import org.springframework.web.multipart.MultipartFile;

/*import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;*/
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * description: rping任务导入
 **/
public interface IRpingImportExcelService {

    /**
     * 下载模板文件
     */
    void download(HttpServletResponse response) throws IOException;

    /**
     * 读取excel文件
     */
    VRpingExcel readExcel(MultipartFile file, HttpServletRequest request) throws Exception;

    /**
     * 保存excel正确数据
     */
    void excelSave(List<RpingTask> excleList, HttpServletRequest request, User user) throws Exception;


    RpingTaskImportDataRecordPO save(RpingTaskImportDataRecordPO rpingTaskImportDataRecordPO);

    void delete(Integer id);

    RpingTaskImportDataRecordPO getById(Integer id);

}
