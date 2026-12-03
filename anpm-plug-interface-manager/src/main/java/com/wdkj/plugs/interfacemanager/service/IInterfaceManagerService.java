package com.wdkj.plugs.interfacemanager.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.InterfaceManagerQuery;
import com.wdkj.plugs.model.po.InterfaceManager;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.vo.VExcel;
import org.apache.ibatis.annotations.Param;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 接口管理业务接口
 *
 * @author MZH
 * @date 2022/02/24
 */
public interface IInterfaceManagerService {

    PageList<InterfaceManager> getList(InterfaceManagerQuery query,List<Integer> orgIds );

    List<InterfaceManager> getAllList(List<Integer> orgIds,InterfaceManagerQuery query);

    void addInterface(InterfaceManager manager);

    void updateInterface(InterfaceManager manager);

    void deleteInterface(String ids);

    Boolean checkRepeat(InterfaceManager manager);

    List<String> titleList();

    String getTemplateFileName();

    List<String> getTitleList() throws IOException;

    void startUseInterface(String ids);

    void stopUseInterface(String ids);

    List<List<Object>> getExcleList(MultipartFile file) throws IOException;

    boolean checkTitleList(List<Object> title) throws IOException;

    List<List<Object>> makeUp(List<Object> title, List<List<Object>> excelList);

    VExcel checkdataList(List<Object> title, List<List<Object>> excelList, String probeId);

    void checkRepeat(VExcel excel, String probeId, Integer orgId);

    void excelAdds(List<List<Object>> excleList, InterfaceManager manager);

    InterfaceManager getOne(Integer id);

    List<SysGether> findSysGether();

    Integer verifyUnique(InterfaceManager interfaceManager);
}
