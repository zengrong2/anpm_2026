package com.wdkj.plugs.virt.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.VirtHostConfigQuery;
import com.wdkj.plugs.model.bo.VirtHostConfigUpdateStateVo;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigCreateVo;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigUpdateVo;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigVo;
import com.wdkj.plugs.virt.service.impl.VirtHostConfigUploadFileServiceImpl;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 虚拟机配置 服务类
 *
 * @author zhengxingquan
 * @since 2023-11-28
 */
public interface IVirtHostConfigService {

    /**
     * 查询虚拟机配置列表
     *
     * @param user  当前登录用户
     * @param query 虚拟机配置请求对象
     * @return 虚拟机配置视图对象集合
     */
    PageList<VirtHostConfigVo> page(User user, VirtHostConfigQuery query);

    /**
     * 获取虚拟机配置信息
     *
     * @param id 虚拟机配置 ID
     * @return 虚拟机配置视图对象
     */
    VirtHostConfigVo getInfoById(Integer id);

    /**
     * 添加虚拟机配置
     *
     * @param user 当前登录用户
     * @param data 虚拟机配置 添加对象
     * @param file
     * @return 操作记录数
     */
    void add(User user, VirtHostConfigCreateVo data, VirtHostConfigUploadFileServiceImpl.ServerFile file) throws Exception;

    /**
     * 更新虚拟机配置
     *
     * @param user 当前登录用户
     * @param data 虚拟机配置 编辑对象
     * @param file
     * @return 操作记录数
     */
    void update(User user, VirtHostConfigUpdateVo data, VirtHostConfigUploadFileServiceImpl.ServerFile file) throws Exception;

    /**
     * 删除虚拟机配置
     *
     * @param ids 虚拟机配置ID集合
     * @return 操作记录数
     */
    void delete(List<Integer> ids);

    void checkParam(VirtHostConfigCreateVo req, User user, VirtHostConfigUploadFileServiceImpl.ServerFile file, Integer id) throws Exception;

    void updateState(VirtHostConfigUpdateStateVo updateStateVo);

    List<VirtHostConfigVo> list(List<Integer> orgIds);

    void uploadile(MultipartFile file);
    void getInfoByIds(List<Integer> ids);
}
