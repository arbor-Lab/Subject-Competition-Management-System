import request from '@/utils/request'

export interface TagLite {
  id: number
  code: string
  name: string
  type: 'DOMAIN' | 'CAPABILITY'
}

export interface DomainWithCapabilities {
  domain: TagLite
  capabilities: TagLite[]
}

export interface TagBootstrapResponse {
  domains: TagLite[]
  capabilities: TagLite[]
  domainMappings: DomainWithCapabilities[]
}

export interface UserTagFact {
  tag: TagLite
  source: string
  selected: boolean
  verified: boolean
  xp: number
  level: number
  confidence: number
  endorsementCount: number
}

export interface UserTagProfile {
  selectedCapabilities: TagLite[]
  recommendedCapabilities: TagLite[]
  verifiedCapabilityIds: number[]
  facts: UserTagFact[]
  reviewDomains: TagLite[]
}

export interface TagRequest {
  code?: string
  nameZh: string
  nameEn?: string
  description?: string
  sortOrder?: number
}

export type TagClassifyContextType = 'USER_PROFILE' | 'COMPETITION' | 'WORK'

export type TagClassifyDecision = 'AUTO_APPLY' | 'PENDING_CONFIRM' | 'IGNORED'

export interface TagAutoClassifyRequest {
  text: string
  contextType: TagClassifyContextType
}

export interface TagAutoClassifyResponse {
  domainCode: string | null
  capabilityCodes: string[]
  confidence: number
  reason: string
  decision: TagClassifyDecision
  degraded: boolean
}

export interface TagAutoClassifyApplyRequest extends TagAutoClassifyRequest {
  targetId?: string
  confirmed?: boolean
}

export interface TagAutoClassifyApplyResponse extends TagAutoClassifyResponse {
  applied: boolean
  source: string | null
  targetId: string | null
}

interface LegacyExpertTagResponse {
  id: number
  name: string
  groupName?: string
  description?: string
  relatedTags?: string[]
}

const buildSyntheticCode = (prefix: string, value: string | number) =>
  `${prefix}-${String(value).trim().toLowerCase().replace(/[^a-z0-9\u4e00-\u9fa5]+/g, '-')}`

const mapLegacyTagBootstrap = (legacyTags: LegacyExpertTagResponse[]): TagBootstrapResponse => {
  const domains: TagLite[] = legacyTags.map(tag => ({
    id: Number(tag.id),
    code: buildSyntheticCode('legacy-domain', tag.id),
    name: tag.name,
    type: 'DOMAIN'
  }))

  const capabilityMap = new Map<string, TagLite>()
  let nextSyntheticId = 100000

  legacyTags.forEach(tag => {
    ;(tag.relatedTags || []).forEach(capabilityName => {
      const key = capabilityName.trim().toLowerCase()
      if (!key || capabilityMap.has(key)) return
      capabilityMap.set(key, {
        id: nextSyntheticId++,
        code: buildSyntheticCode('legacy-capability', capabilityName),
        name: capabilityName,
        type: 'CAPABILITY'
      })
    })
  })

  const capabilities = Array.from(capabilityMap.values())
  const capabilityNameMap = new Map(capabilities.map(tag => [tag.name.trim().toLowerCase(), tag]))

  const domainMappings: DomainWithCapabilities[] = legacyTags.map(tag => ({
    domain: {
      id: Number(tag.id),
      code: buildSyntheticCode('legacy-domain', tag.id),
      name: tag.name,
      type: 'DOMAIN'
    },
    capabilities: (tag.relatedTags || [])
      .map(name => capabilityNameMap.get(name.trim().toLowerCase()))
      .filter(Boolean) as TagLite[]
  }))

  return {
    domains,
    capabilities,
    domainMappings
  }
}

export const getTagBootstrap = () => {
  return request<any, TagBootstrapResponse>({
    url: '/metadata/tags/bootstrap',
    method: 'get'
  }).catch(async (error) => {
    console.warn('Falling back to legacy expert tag metadata', error)
    const legacyTags = await request<any, LegacyExpertTagResponse[]>({
      url: '/metadata/expert-tags',
      method: 'get'
    })
    return mapLegacyTagBootstrap(Array.isArray(legacyTags) ? legacyTags : [])
  })
}

export const updateProfileTags = (selectedCapabilityIds: number[]) => {
  return request<any, UserTagProfile>({
    url: '/users/me/profile-tags',
    method: 'put',
    data: { selectedCapabilityIds }
  })
}

export const updateUserReviewDomains = (userId: string, reviewDomainIds: number[]) => {
  return request<any, UserTagProfile>({
    url: `/users/${userId}/review-domains`,
    method: 'put',
    data: { reviewDomainIds }
  })
}

export const getAdminDomains = () => {
  return request<any, TagLite[]>({
    url: '/admin/tags/domains',
    method: 'get'
  })
}

export const getAdminCapabilities = () => {
  return request<any, TagLite[]>({
    url: '/admin/tags/capabilities',
    method: 'get'
  })
}

export const createDomain = (data: TagRequest) => {
  return request<any, TagLite>({
    url: '/admin/tags/domains',
    method: 'post',
    data
  })
}

export const createCapability = (data: TagRequest) => {
  return request<any, TagLite>({
    url: '/admin/tags/capabilities',
    method: 'post',
    data
  })
}

export const updateDomain = (id: number, data: TagRequest) => {
  return request<any, TagLite>({
    url: `/admin/tags/domains/${id}`,
    method: 'put',
    data
  })
}

export const updateCapability = (id: number, data: TagRequest) => {
  return request<any, TagLite>({
    url: `/admin/tags/capabilities/${id}`,
    method: 'put',
    data
  })
}

export const updateDomainCapabilities = (id: number, capabilityIds: number[]) => {
  return request<any, DomainWithCapabilities>({
    url: `/admin/tags/domains/${id}/capabilities`,
    method: 'put',
    data: { capabilityIds }
  })
}

export const deleteTag = (id: number) => {
  return request({
    url: `/admin/tags/${id}`,
    method: 'delete'
  })
}

export const autoClassifyTags = (data: TagAutoClassifyRequest) => {
  return request<any, TagAutoClassifyResponse>({
    url: '/tags/auto-classify',
    method: 'post',
    data
  })
}

export const applyAutoClassifyTags = (data: TagAutoClassifyApplyRequest) => {
  return request<any, TagAutoClassifyApplyResponse>({
    url: '/tags/auto-classify/apply',
    method: 'post',
    data
  })
}
