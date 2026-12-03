package com.wdkj.plugs.iconManage.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.iconManage.dao.mysql.BackgroundImageDao;
import com.wdkj.plugs.iconManage.service.IBackgroundImageService;
import com.wdkj.plugs.model.bo.BackgroundImageQuery;
import com.wdkj.plugs.model.po.BackgroundImage;
import com.wdkj.plugs.model.vo.BackgroundImageVo;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.servlet.ServletUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.util.WebUtils;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@Service
public class IBackgroundImageImpl implements IBackgroundImageService {

    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(IconManageServiceImpl.class);

    @Autowired
    private BackgroundImageDao backgroundImageDao;

    @Override
    public PageList<BackgroundImageVo> getPageList(BackgroundImageQuery backgroundImageQuery) {
        PageBounds pageBounds = new PageBounds(backgroundImageQuery.getPageNo(), backgroundImageQuery.getPageSize());
        PageList<BackgroundImageVo> pageList = backgroundImageDao.getPageList(backgroundImageQuery, pageBounds);
        if(!CollectionUtils.isEmpty(pageList)){
            // 英文国际化
            if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
                pageList.stream().filter(backgroundImageVo -> {
                    return Objects.nonNull(backgroundImageVo.getDefaultStatus()) && backgroundImageVo.getDefaultStatus() == 1;
                }).forEach(backgroundImageVo -> {
                    backgroundImageVo.setName("Default Background Image");
                });
            }
        }
        return pageList;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> insert(BackgroundImage backgroundImage, HttpServletRequest request) throws ServiceException {
        //处理图片格式
        if (handleBackgroundImage(backgroundImage, request))
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("lisence.FileSizeExceeds"));

        backgroundImage.setCreateTime(new Date());
        backgroundImage.setModifyTime(new Date());
        backgroundImageDao.insert(backgroundImage);
        LogContent data = new LogContent();
        data.setId(backgroundImage.getId() != null ? String.valueOf(backgroundImage.getId()) : "");
        return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 处理背景图片
     *
     * @param backgroundImage
     * @param request
     * @return
     * @throws ServiceException
     */
    private boolean handleBackgroundImage(BackgroundImage backgroundImage, HttpServletRequest request) throws ServiceException {
        MultipartFile file = null;
        boolean isMultipart = ServletUtils.isMultipartRequest(request);
        if (isMultipart) {
            MultipartHttpServletRequest multipartRequest = ServletUtils.getMultipartRequest(request);
            file = multipartRequest.getFile("file");
        }
        if (file != null) {
            fileFormatCheck("png,jpeg,jpg,bmp,gif", file);
            if (file.getSize() > BaseConstant.FIGURE_50 * BaseConstant.FIGURE_1024 * BaseConstant.FIGURE_1024) {
                return true;
            }
            byte[] bytes = null;
            try {
                bytes = file.getBytes();
            } catch (Exception e) {
                throw new RuntimeException(localeMessage.getMessage("lisence.TRFIIE"));
            }
            backgroundImage.setImage(bytes);
        }
        return false;
    }

    /**
     * 检查文件格式
     *
     * @param fileFormats
     * @param file
     * @throws ServiceException
     */
    public void fileFormatCheck(String fileFormats, MultipartFile file) throws ServiceException {
        if (!Objects.isNull(file) && !file.isEmpty()) {
            List<String> formats = Arrays.asList(fileFormats.split(","));
            String fileName = file.getOriginalFilename();
            if (fileName.indexOf(".") != -1) {
                String fileFormat = fileName.substring(fileName.lastIndexOf(".") + 1, fileName.length());
                if (!formats.contains(fileFormat.toLowerCase())) {
                    throw new ServiceException(this.localeMessage.getMessage("core.file1") + " " + fileFormats + " " + this.localeMessage.getMessage("core.file2"));
                }
            } else {
                throw new ServiceException(this.localeMessage.getMessage("core.file1") + " " + fileFormats + " " + this.localeMessage.getMessage("core.file2"));
            }
        } else {
            throw new ServiceException(this.localeMessage.getMessage("core.fileIsNull"));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> update(BackgroundImage backgroundImage, HttpServletRequest request) {
        BackgroundImageVo LegalResourcePoolVo = backgroundImageDao.getDetailById(backgroundImage.getId());
        if (null == LegalResourcePoolVo) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backgroundimage.dataIsNotExist"));
        }
        backgroundImage.setModifyTime(new Date());
        // 更新数据
        backgroundImageDao.updateByPrimaryKey(backgroundImage);
        LogContent data = new LogContent();
        data.setId(backgroundImage.getId() != null ? String.valueOf(backgroundImage.getId()) : "");
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 详情
     *
     * @param id
     * @return
     */
    @Override
    public BackgroundImageVo getDetailById(Integer id) {

        return backgroundImageDao.getDetailById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> delete(String idsStr) {

        List<Integer> idsList = Arrays.asList(idsStr.split(",")).stream().map(id -> Integer.parseInt(id)).collect(Collectors.toList());
        int groupSize = 1000; // 每个组的最大大小1000
        List<List<Integer>> idsGroups = new ArrayList<>();
        if (idsList.size() > groupSize) {
            for (int i = 0; i < idsList.size(); i += groupSize) {
                List<Integer> group = idsList.stream()
                        .skip(i)
                        .limit(groupSize)
                        .collect(Collectors.toList());
                idsGroups.add(group);
            }
            for (List<Integer> ids : idsGroups) {
                backgroundImageDao.deleteByIds(ids);
                backgroundImageDao.deletePhysicTopologyByBackgroundImageId(ids);
                backgroundImageDao.deletePathTopologyByBackgroundImageId(ids);
            }
        } else {
            backgroundImageDao.deleteByIds(idsList);
            backgroundImageDao.deletePhysicTopologyByBackgroundImageId(idsList);
            backgroundImageDao.deletePathTopologyByBackgroundImageId(idsList);
        }
        LogContent data = new LogContent();
        data.setId(idsStr);
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public List<BackgroundImageVo> findBackgroundImageVo() {
        List<BackgroundImageVo> list = backgroundImageDao.findBackgroundImageVo();
        return list;
    }


    @Override
    public Result<?> checkParam(BackgroundImage backgroundImage) {
        if (StringUtils.isNotBlank(backgroundImage.getName())) {
            ResultCk result = CheckUtil.checkStringLength(backgroundImage.getName(), 50);
            if (!result.isSuccess()) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backgroundimage.name").concat(result.getMsg()));
            }
        } else {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backgroundimage.nameIsEmpty"));
        }

        if (null == backgroundImage.getImage()) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backgroundimage.imageIsEmpty"));
        }

        // 判断名称是否存在
        BackgroundImage existsImage = new BackgroundImage();
        existsImage.setName(backgroundImage.getName());
        existsImage.setNotEqId(backgroundImage.getId());
        int count = backgroundImageDao.backgroundImageIsExists(existsImage);
        if (count > 0) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backgroundimage.nameIsExists"));
        }
        return new Result<>(MessageEnum.SUCCESS);
    }
}
