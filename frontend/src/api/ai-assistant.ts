import request from '@/utils/request'
import type { TeammateRecommendationResponse } from '@/api/recommendation'

export type AiAssistantMode = 'CONSULT' | 'SKILL_ANALYSIS' | 'TEAM_SUGGESTION'
export type AiResponseSource = 'LLM' | 'FALLBACK'

export interface AiReferenceDto {
  type: string
  id: string
  title: string
  description?: string
  url?: string | null
}

export interface SkillAnalysisResponse {
  summary: string
  responseSource: AiResponseSource
  degraded: boolean
  warning?: string | null
  assistantUid?: string | null
  strengths: string[]
  weaknesses: string[]
  suggestedTags: string[]
  suitableCompetitionTypes: string[]
  profileCompletionSuggestions: string[]
  references: AiReferenceDto[]
}

export interface TeamSuggestionResponse {
  teamId: number
  recruitmentId?: number | null
  summary: string
  responseSource: AiResponseSource
  degraded: boolean
  warning?: string | null
  assistantUid?: string | null
  missingSkills: string[]
  nextSteps: string[]
  references: AiReferenceDto[]
  recommendations: TeammateRecommendationResponse[]
}

export interface AiChatResponse {
  reply: string
  mode: AiAssistantMode
  responseSource: AiResponseSource
  degraded: boolean
  warning?: string | null
  assistantUid?: string | null
  references: AiReferenceDto[]
  suggestions: string[]
  skillAnalysis?: SkillAnalysisResponse | null
  teamSuggestion?: TeamSuggestionResponse | null
  actionOnly?: boolean | null
  actionLabel?: string | null
  actionPath?: string | null
  actionQuery?: Record<string, string> | null
  modelName?: string | null
  teamOptions?: TeamOption[] | null
}

export interface AiChatRequest {
  message: string
  mode: AiAssistantMode
  teamId?: number
  competitionId?: number
}

export interface TeamOption {
  teamId: number
  teamName: string
  competitionTitle: string
}

export interface SuggestedQuestion {
  label: string
  prompt: string
  contextTag: string
}

export interface SuggestedQuestionsResponse {
  mode: AiAssistantMode
  questions: SuggestedQuestion[]
}

export const aiChat = (data: AiChatRequest) => {
  return request<any, AiChatResponse>({
    url: '/ai-assistant/chat',
    method: 'post',
    data
  })
}

export const getProfileAnalysis = () => {
  return request<any, SkillAnalysisResponse>({
    url: '/ai-assistant/profile-analysis',
    method: 'get'
  })
}

export const getTeamSuggestions = (teamId?: number) => {
  return request<any, TeamSuggestionResponse>({
    url: '/ai-assistant/team-suggestions',
    method: 'get',
    params: teamId ? { teamId } : undefined
  })
}

export const getSuggestedQuestions = (competitionId?: number, teamId?: number) => {
  return request<any, SuggestedQuestionsResponse>({
    url: '/ai-assistant/suggested-questions',
    method: 'get',
    params: { competitionId, teamId }
  })
}
