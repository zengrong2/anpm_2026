package com.wdkj.plugs.virt.service.impl;

import com.wdkj.plugs.model.po.VirtHostConfigPO;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigVo;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/12/11
 * 描述：
 */
public interface IVirtHostConfigUploadFileService {

    void uploadFile(VirtHostConfigPO po, VirtHostConfigUploadFileServiceImpl.ServerFile serverFile);

    void deleteFile(VirtHostConfigPO beforePo);

    void settingFileName(VirtHostConfigPO data, VirtHostConfigVo configVo);
}
