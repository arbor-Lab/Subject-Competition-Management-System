package com.example.subject_competition_management_system.utils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class AvatarUtils {
    private static final String DICEBEAR_HOST = "api.dicebear.com";
    private static final String DICEBEAR_INITIALS_PATH = "/initials/";
    private static final String DICEBEAR_BOTTTS_PATH = "/bottts/";
    private static final String DEFAULT_FONT_SIZE = "fontSize=40";
    private static final String DEFAULT_SCALE = "scale=80";
    private static final String DEFAULT_BACKGROUND = "backgroundColor=";

    /**
     * 根据昵称和背景色生成默认头像 URL
     */
    public static String generateDefaultAvatar(String nickname, String hexColor) {
        if (nickname == null || nickname.trim().isEmpty()) {
            nickname = "User";
        }
        if (hexColor == null || hexColor.trim().isEmpty()) {
            hexColor = "3b82f6"; // 默认蓝色
        }
        hexColor = hexColor.replace("#", "");
        
        try {
            String name = nickname.trim();
            String processedName;

            // 逻辑 1: 中文姓名处理 (取后两个字)
            if (name.matches(".*[\\u4e00-\\u9fa5].*")) {
                // 过滤掉非中文字符，只保留中文进行截取
                String chineseOnly = name.replaceAll("[^\\u4e00-\\u9fa5]", "");
                if (chineseOnly.length() > 2) {
                    processedName = chineseOnly.substring(chineseOnly.length() - 2);
                } else {
                    processedName = chineseOnly;
                }
                
                // 移除空格插入逻辑，避免第三方服务解析错误
                // if (processedName.length() == 2) {
                //    processedName = processedName.charAt(0) + " " + processedName.charAt(1);
                // }
            } 
            // 逻辑 2: 英文/其他姓名处理 (主流 App 风格: 取首字母缩写)
            else {
                String[] words = name.split("\\s+");
                if (words.length >= 2) {
                    // 取前两个单词的首字母，如 "John Doe" -> "JD"
                    processedName = (words[0].substring(0, 1) + words[1].substring(0, 1)).toUpperCase();
                } else if (name.length() >= 2) {
                    // 单个单词取前两个字母，如 "Admin" -> "AD"
                    processedName = name.substring(0, 2).toUpperCase();
                } else {
                    processedName = name.toUpperCase();
                }
            }
            
            String encodedName = URLEncoder.encode(processedName, StandardCharsets.UTF_8.toString());
            // 使用 DiceBear 替代 ui-avatars.com，并调整 fontSize=40 和 scale=80 以减小文字占比
            return String.format("https://api.dicebear.com/7.x/initials/svg?seed=%s&backgroundColor=%s&fontSize=40&scale=80", encodedName, hexColor);
        } catch (Exception e) {
            // 回退方案
            return String.format("https://api.dicebear.com/7.x/initials/svg?seed=User&backgroundColor=%s&fontSize=40&scale=80", hexColor);
        }
    }

    public static boolean shouldGenerateDefaultAvatar(String avatar) {
        if (avatar == null || avatar.trim().isEmpty()) {
            return true;
        }

        String normalized = avatar.trim();
        if (normalized.contains("ui-avatars.com")) {
            return true;
        }

        if (normalized.contains(DICEBEAR_HOST)) {
            return !isSupportedDicebearAvatar(normalized);
        }

        return !isStoredUploadAvatar(normalized);
    }

    public static boolean isSupportedAvatarValue(String avatar) {
        if (avatar == null || avatar.trim().isEmpty()) {
            return false;
        }

        String normalized = avatar.trim();
        return isGeneratedInitialsAvatar(normalized) || isStoredUploadAvatar(normalized);
    }

    public static boolean isGeneratedInitialsAvatar(String avatar) {
        return avatar != null
                && avatar.contains(DICEBEAR_HOST)
                && avatar.contains(DICEBEAR_INITIALS_PATH)
                && avatar.contains(DEFAULT_BACKGROUND)
                && avatar.contains(DEFAULT_FONT_SIZE)
                && avatar.contains(DEFAULT_SCALE);
    }

    public static boolean isStoredUploadAvatar(String avatar) {
        return avatar != null
                && (avatar.startsWith("/files/view/")
                || avatar.startsWith("/api/files/view/"));
    }

    public static boolean isSupportedDicebearAvatar(String avatar) {
        if (avatar == null || !avatar.contains(DICEBEAR_HOST)) {
            return false;
        }

        if (avatar.contains(DICEBEAR_INITIALS_PATH)) {
            return isGeneratedInitialsAvatar(avatar);
        }

        return avatar.contains(DICEBEAR_BOTTTS_PATH)
                && avatar.contains(DEFAULT_BACKGROUND);
    }

    public static String resolveAvatarName(String realName, String nickname, String uid, java.util.Collection<String> roles) {
        return UserNameUtils.resolveAvatarName(realName, nickname, uid, roles);
    }

    /**
     * 根据角色获取背景颜色
     */
    public static String getColorByRole(java.util.Collection<String> roles) {
        if (roles == null || roles.isEmpty()) return "3b82f6"; // 学生/默认蓝
        
        if (roles.contains("GROUP")) return "f59e0b"; // 队伍/群组琥珀色
        if (roles.contains("ROLE_ADMIN") || roles.contains("ROLE_DEPT_ADMIN")) return "9333ea"; // 管理员紫
        if (roles.contains("ROLE_TEACHER")) return "4f46e5"; // 教师靛蓝
        return "3b82f6"; // 学生蓝
    }
}
