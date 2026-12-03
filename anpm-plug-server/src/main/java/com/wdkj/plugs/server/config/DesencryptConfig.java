//package com.wdkj.plugs.server.config;
//
//import com.wdkj.plugs.utils.sm234.Sm4Util;
//import org.jasypt.encryption.StringEncryptor;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.stereotype.Component;
//import sun.misc.BASE64Decoder;
//import sun.misc.BASE64Encoder;
//
///**
// *
// * 加密
// *
// * @author: lewis
// * @date: 2026-01-14 14:46
// **/
//
//@Component("desencrypt")
//public class DesencryptConfig implements StringEncryptor {
//
//    private static Logger log = LoggerFactory.getLogger(DesencryptConfig.class);
//    String name = "ODZDNjMxODBDMjgwNkVEMUY0N0I4NTlERTUwMTIxNUI=";
//    final BASE64Encoder encoder = new BASE64Encoder();
//    final BASE64Decoder decoder = new BASE64Decoder();
//
//    @Override
//    public String encrypt(final String message) {
//        try {
//            String key2 = new String(decoder.decodeBuffer(name), "UTF-8");
//            String str = Sm4Util.encryptEcb(key2, message);//sm4加密
//            return str;
//        } catch (Exception e) {
//            return e.getMessage();
//        }
//    }
//
//    @Override
//    public String decrypt(final String encryptedMessage) {
//        try {
//            String key2 = new String(decoder.decodeBuffer(name), "UTF-8");
//            String jsons = Sm4Util.decryptEcb(key2, encryptedMessage);//解密
//            return jsons;
//        } catch (Exception e) {
//            return e.getMessage();
//        }
//    }
//
//    public static void main(String[] args) {
//        try {
//            final BASE64Encoder encoder = new BASE64Encoder();
//            final BASE64Decoder decoder = new BASE64Decoder();
//            String key1 = "86C63180C2806ED1F47B859DE501215B";        //自定义的32位16进制秘钥
//            String encodedText = encoder.encode(key1.getBytes());
//            String key = "ODZDNjMxODBDMjgwNkVEMUY0N0I4NTlERTUwMTIxNUI=";
//            System.out.println("key：" + encodedText);
//            //解码
//            String key2 = new String(decoder.decodeBuffer(key), "UTF-8");
//            System.out.println("key2：" + key2);
//            String json1 = "default";
//            String json2 = "wdkj@2021!";
//            String json3 = "wdkj";
//            String json4 = "Wdkj@2019!";
//
//            String cipher1 = Sm4Util.encryptEcb(key2, json1);//sm4加密
//            String cipher2 = Sm4Util.encryptEcb(key2, json2);//sm4加密
//            String cipher3 = Sm4Util.encryptEcb(key2, json3);//sm4加密
//            String cipher4 = Sm4Util.encryptEcb(key2, json4);//sm4加密
//            System.out.println("加密后1：" + cipher1);
//            System.out.println("加密后2：" + cipher2);
//            System.out.println("加密后3：" + cipher3);
//            System.out.println("加密后4：" + cipher4);
//
//
//            System.out.println("校验：" + Sm4Util.verifyEcb(key2, cipher1, json1));//校验加密前后是否为同一数据
//            String d1 = Sm4Util.decryptEcb(key2, cipher1);//解密
//            String d2 = Sm4Util.decryptEcb(key2, cipher2);//解密
//            String d3 = Sm4Util.decryptEcb(key2, cipher3);//解密
//            String d4 = Sm4Util.decryptEcb(key2, cipher4);//解密
//            System.out.println("解密后1：" + d1);
//            System.out.println("解密后2：" + d2);
//            System.out.println("解密后3：" + d3);
//            System.out.println("解密后4：" + d4);
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
//
//    }
//}
//
