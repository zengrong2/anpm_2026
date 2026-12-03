package com.wdkj.plugs.virt.web;


import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.VirtHostCollectDataQuery;
import com.wdkj.plugs.model.po.VirtHostCollectDataPO;
import com.wdkj.plugs.model.vo.virt.VirtHostCollectDataVo;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigVo;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.virt.service.IVirtHostCollectDataService;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 * 宿主机管理-采集数据 前端控制器
 * </p>
 *
 * @author wl
 * @since 2023-12-01
 */
@RestController
@RequestMapping("/virt/hostInfo")

@Validated
public class VirtHostCollectDataController extends MController {

    private static final Logger logger = LoggerFactory.getLogger(VirtHostCollectDataController.class);

    @Resource
    private IVirtHostCollectDataService virtHostCollectDataService;

    @Resource
    private IOrgQueryService orgQueryService;

    
    @PostMapping("/list")
    public Result<?> page(@RequestBody VirtHostCollectDataQuery query, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (query.getOrgId() != null) {
                query.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(query.getOrgId(), user));
                query.setOrgId(null);
            } else {
                List<Integer> orgIds = null;
                Integer roleRange = user.getRoleRange();
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        orgIds = user.getOrg().getChildrenIds();
                    }
                }
                query.setOrgIds(orgIds);
            }
            PageList<VirtHostCollectDataPO> page = virtHostCollectDataService.list(user, query);
            return new Result<>(MessageEnum.SUCCESS,
                    super.toMyPage(page, new ArrayList<>(page), query.getPageSize()));
        } catch (Exception e) {
            logger.error("VirtHostCollectDataController List Error : ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }


    }

}
