package com.example.subject_competition_management_system.controller;

import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyApplyRequest;
import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyApplyResponse;
import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyRequest;
import com.example.subject_competition_management_system.dto.tag.TagAutoClassifyResponse;
import com.example.subject_competition_management_system.dto.tag.TagClassifyContextType;
import com.example.subject_competition_management_system.exception.ResourceNotFoundException;
import com.example.subject_competition_management_system.security.services.UserDetailsImpl;
import com.example.subject_competition_management_system.service.TagAutoClassifyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/tags")
public class TagAutoClassifyController {

    private final TagAutoClassifyService tagAutoClassifyService;

    public TagAutoClassifyController(TagAutoClassifyService tagAutoClassifyService) {
        this.tagAutoClassifyService = tagAutoClassifyService;
    }

    @PostMapping("/auto-classify")
    public ResponseEntity<TagAutoClassifyResponse> autoClassify(@Valid @RequestBody TagAutoClassifyRequest request) {
        return ResponseEntity.ok(tagAutoClassifyService.classify(request.getText(), request.getContextType()));
    }

    @PostMapping("/auto-classify/apply")
    public ResponseEntity<?> autoClassifyAndApply(@AuthenticationPrincipal UserDetailsImpl userDetails,
                                                  @Valid @RequestBody TagAutoClassifyApplyRequest request) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "无权对目标资源应用自动归类标签"));
        }
        TagAutoClassifyService.OperatorContext operator = toOperatorContext(userDetails);
        if (!hasFastFailApplyPermission(operator, request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "无权对目标资源应用自动归类标签"));
        }
        try {
            TagAutoClassifyApplyResponse response = tagAutoClassifyService.classifyAndApply(request, operator);
            return ResponseEntity.ok(response);
        } catch (AccessDeniedException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", ex.getMessage() != null ? ex.getMessage() : "无权对目标资源应用自动归类标签"));
        } catch (ResourceNotFoundException ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", ex.getMessage()));
        }
    }

    private TagAutoClassifyService.OperatorContext toOperatorContext(UserDetailsImpl userDetails) {
        Set<String> roles = userDetails.getAuthorities() == null
                ? Set.of()
                : userDetails.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .collect(Collectors.toSet());
        return new TagAutoClassifyService.OperatorContext(
                userDetails.getUid(),
                roles,
                userDetails.getDepartmentId()
        );
    }

    private boolean hasFastFailApplyPermission(TagAutoClassifyService.OperatorContext operator,
                                               TagAutoClassifyApplyRequest request) {
        if (operator == null || request == null || request.getContextType() == null) {
            return false;
        }
        if (request.getContextType() == TagClassifyContextType.USER_PROFILE) {
            String targetId = request.getTargetId() != null ? request.getTargetId().trim() : "";
            return targetId.isEmpty() || targetId.equals(operator.uid()) || operator.isAdmin();
        }
        if (request.getContextType() == TagClassifyContextType.COMPETITION) {
            return operator.isAdmin() || operator.isTeacher();
        }
        // WORK 上下文需结合作品与队伍归属权校验，交由服务层统一执行 404/403 判定。
        return request.getContextType() == TagClassifyContextType.WORK;
    }
}
