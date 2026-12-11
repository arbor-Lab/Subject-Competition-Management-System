package com.example.subject_competition_management_system.service;

import com.example.subject_competition_management_system.config.ExpertTagCatalog;
import com.example.subject_competition_management_system.dto.experttag.ExpertTagRequest;
import com.example.subject_competition_management_system.dto.experttag.ExpertTagResponse;
import com.example.subject_competition_management_system.entity.ExpertTag;
import com.example.subject_competition_management_system.repository.ExpertTagRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpertTagServiceTest {

    @Mock
    private ExpertTagRepository expertTagRepository;

    @InjectMocks
    private ExpertTagService expertTagService;

    @Test
    void getAllTagResponsesReturnsOnlyDomainTags() {
        ExpertTag ai = createTag(1L, "人工智能与大模型应用", ExpertTagCatalog.DOMAIN_GROUP);
        ExpertTag software = createTag(2L, "软件工程与全栈开发", ExpertTagCatalog.DOMAIN_GROUP);

        when(expertTagRepository.findAllByGroupNameOrderByNameAsc(ExpertTagCatalog.DOMAIN_GROUP))
                .thenReturn(List.of(ai, software));

        List<ExpertTagResponse> responses = expertTagService.getAllTagResponses();

        assertThat(responses).extracting(ExpertTagResponse::getName)
                .containsExactly("人工智能与大模型应用", "软件工程与全栈开发");
        verify(expertTagRepository).findAllByGroupNameOrderByNameAsc(ExpertTagCatalog.DOMAIN_GROUP);
    }

    @Test
    void createTagDefaultsToDomainAndKeepsRelatedTagsSkillOnly() {
        ExpertTag machineLearning = createTag(10L, "机器学习", ExpertTagCatalog.SKILL_GROUP);
        ExpertTag softwareDomain = createTag(20L, "软件工程与全栈开发", ExpertTagCatalog.DOMAIN_GROUP);

        when(expertTagRepository.findByNameIgnoreCase("人工智能与大模型应用")).thenReturn(Optional.empty());
        when(expertTagRepository.findByNameIgnoreCase("机器学习")).thenReturn(Optional.of(machineLearning));
        when(expertTagRepository.findByNameIgnoreCase("软件工程与全栈开发")).thenReturn(Optional.of(softwareDomain));
        when(expertTagRepository.findByNameIgnoreCase("提示词工程")).thenReturn(Optional.empty());

        AtomicLong nextId = new AtomicLong(100L);
        List<ExpertTag> saved = new ArrayList<>();
        when(expertTagRepository.save(any(ExpertTag.class))).thenAnswer(invocation -> {
            ExpertTag tag = invocation.getArgument(0);
            if (tag.getId() == null) {
                tag.setId(nextId.getAndIncrement());
            }
            saved.add(tag);
            return tag;
        });

        ExpertTagRequest request = new ExpertTagRequest();
        request.setName("人工智能与大模型应用");
        request.setGroupName("技能");
        request.setDescription("覆盖生成式 AI 与模型落地");
        request.setRelatedTags(List.of("机器学习", "人工智能与大模型应用", "软件工程与全栈开发", "机器学习", "提示词工程"));

        ExpertTagResponse response = expertTagService.createTag(request);

        assertThat(response.getGroupName()).isEqualTo(ExpertTagCatalog.DOMAIN_GROUP);
        assertThat(response.getRelatedTags()).containsExactly("机器学习", "提示词工程");
        assertThat(saved).anySatisfy(tag -> {
            assertThat(tag.getName()).isEqualTo("提示词工程");
            assertThat(tag.getGroupName()).isEqualTo(ExpertTagCatalog.SKILL_GROUP);
        });
        verify(expertTagRepository).findByNameIgnoreCase(eq("人工智能与大模型应用"));
    }

    private ExpertTag createTag(Long id, String name, String groupName) {
        ExpertTag tag = new ExpertTag();
        tag.setId(id);
        tag.setName(name);
        tag.setGroupName(groupName);
        return tag;
    }
}
