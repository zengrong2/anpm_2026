package com.wdkj.plugs.server.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;

@Controller
public class RouterController
{

	private static final Logger logger = LoggerFactory.getLogger(RouterController.class);

//	@RequestMapping(value = "/", method = RequestMethod.GET)
//	public String routerRoleGet()
//	{
//		return Constants.USER_LOGIN_PAGE;
//	}

//	@Autowired
//	private WebProperties webProperties;

	// @ResponseBody
//	@RequestMapping(value = "/{para}/", method = RequestMethod.GET)//produces = MediaType.APPLICATION_XHTML_XML_VALUE
//	public String routerGet(@PathVariable String para, HttpServletRequest request)
//	{
//		logger.info("===routerRoleGet={}",para);
//		return "/index.html";
//	}
//	
//	
//	@RequestMapping(value = "/role", method = RequestMethod.GET)
//	public String routerRoleGet()
//	{
//		
//		logger.info("===routerRoleGet-----/anpm-plug-role-ui/index.html");
//		return "/anpm-plug-role-ui/index.html";
//	}
//	
//	
//
//	@RequestMapping(value = "/{para}", method = RequestMethod.POST, produces = MediaType.APPLICATION_XHTML_XML_VALUE)
//	public String routerPost(@PathVariable String para)
//	{
//		logger.info("router={},method={}", "/anpm-plug-" + para + "-ui/index.html", "POST");
//		return "/anpm-plug-" + para + "-ui/index.html";
//	}

}
