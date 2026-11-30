package com.zjude.web.controller.mini;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.zjude.common.annotation.Log;
import com.zjude.common.core.controller.BaseController;
import com.zjude.common.core.domain.AjaxResult;
import com.zjude.common.core.domain.entity.SysUser;
import com.zjude.common.core.domain.model.LoginUser;
import com.zjude.common.enums.BusinessType;
import com.zjude.integrated.wechat.WechatAccessTokenService;
import com.zjude.framework.web.service.TokenService;
import com.zjude.system.service.ISysUserService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Authenticated self-service operations for a mini-program user's profile. */
@RestController
@Validated
@RequestMapping("/api/mini/user/profile")
public class MiniUserProfileController extends BaseController
{
    private static final String PHONE_NUMBER_URL = "https://api.weixin.qq.com/wxa/business/getuserphonenumber";

    @Resource private ISysUserService userService;
    @Resource private TokenService tokenService;
    @Resource private WechatAccessTokenService wechatAccessTokenService;

    /** Persist the OSS URL returned by the shared upload service as the current user's avatar. */
    @Log(title = "小程序用户头像", businessType = BusinessType.UPDATE)
    @PutMapping("/avatar")
    public AjaxResult updateAvatar(@Valid @RequestBody AvatarBody body)
    {
        LoginUser loginUser = getLoginUser();
        if (!userService.updateUserAvatar(loginUser.getUsername(), body.avatarUrl()))
        {
            return error("头像保存失败，请稍后重试");
        }

        loginUser.getUser().setAvatar(body.avatarUrl());
        tokenService.setLoginUser(loginUser);
        return success();
    }

    /** Exchange the one-time WeChat phone authorization code and bind its verified number. */
    @PostMapping("/phone-number")
    public AjaxResult bindPhoneNumber(@Valid @RequestBody PhoneNumberBody body)
    {
        LoginUser loginUser = getLoginUser();
        try
        {
            JSONObject payload = new JSONObject();
            payload.put("code", body.code());
            String accessToken = URLEncoder.encode(wechatAccessTokenService.getAccessToken(), StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(PHONE_NUMBER_URL + "?access_token=" + accessToken))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(JSON.toJSONString(payload), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            JSONObject result = JSON.parseObject(response.body());
            if (result == null || (result.getInteger("errcode") != null && result.getInteger("errcode") != 0))
            {
                return error("微信手机号授权校验失败，请重新授权");
            }

            JSONObject phoneInfo = result.getJSONObject("phone_info");
            String phoneNumber = phoneInfo == null ? null : phoneInfo.getString("purePhoneNumber");
            if (phoneNumber == null || phoneNumber.isBlank())
            {
                phoneNumber = phoneInfo == null ? null : phoneInfo.getString("phoneNumber");
            }
            if (phoneNumber == null || !phoneNumber.matches("^1\\d{10}$"))
            {
                return error("微信未返回有效的中国大陆手机号");
            }

            SysUser boundUser = userService.selectUserByPhoneNumber(phoneNumber);
            SysUser user = loginUser.getUser();
            if (boundUser != null && !Objects.equals(boundUser.getUserId(), user.getUserId()))
            {
                return error("该手机号已绑定其他账号，请先使用原账号登录");
            }

            user.setPhoneNumber(phoneNumber);
            if (userService.updateUserProfile(user) <= 0)
            {
                return error("手机号绑定失败，请稍后重试");
            }
            tokenService.setLoginUser(loginUser);
            return success().put("phoneNumber", phoneNumber);
        }
        catch (InterruptedException exception)
        {
            Thread.currentThread().interrupt();
            return error("手机号授权被中断，请重试");
        }
        catch (Exception exception)
        {
            return error("手机号授权失败，请稍后重试");
        }
    }

    public record AvatarBody(
            @NotBlank(message = "头像地址不能为空")
            @Size(max = 500, message = "头像地址过长")
            @Pattern(regexp = "^https?://\\S+$", message = "头像必须使用上传后返回的 OSS 地址")
            String avatarUrl)
    {
    }

    public record PhoneNumberBody(
            @NotBlank(message = "微信手机号授权码不能为空")
            @Size(max = 256, message = "微信手机号授权码无效")
            String code)
    {
    }
}
