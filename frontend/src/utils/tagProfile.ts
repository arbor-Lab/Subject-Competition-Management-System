import type { TagLite, UserTagProfile } from '@/api/tags'

type TagLike = string | TagLite | { id?: number; name?: string } | null | undefined
type TagProfileLike = Partial<UserTagProfile> | null | undefined

const isNamedTag = (tag: TagLike): tag is TagLite | { id?: number; name?: string } => {
  return typeof tag === 'object' && tag !== null
}

export const getTagName = (tag: TagLike) => {
  if (typeof tag === 'string') return tag
  if (isNamedTag(tag) && typeof tag.name === 'string') return tag.name
  return ''
}

export const getTagNames = (tags: TagLike[] | null | undefined) => {
  return (tags || []).map(getTagName).filter(Boolean)
}

const getTagProfile = (user: any): TagProfileLike => {
  return user?.tagProfile
}

export const getCompetitionTagLabels = (competition: any) => {
  const domainTags = getTagNames(competition?.domains)
  if (domainTags.length > 0) return domainTags
  return getTagNames(competition?.expertTags)
}

export const getSuggestedCapabilityLabels = (competition: any) => {
  return getTagNames(competition?.suggestedCapabilities)
}

export const getUserCapabilityLabels = (user: any) => {
  const directTags = getTagNames(user?.selectedCapabilities)
  if (directTags.length > 0) return directTags

  const profileTags = getTagNames(getTagProfile(user)?.selectedCapabilities)
  if (profileTags.length > 0) return profileTags

  return getTagNames(user?.skillTags)
}

export const getUserReviewDomainLabels = (user: any) => {
  const directTags = getTagNames(user?.reviewDomains)
  if (directTags.length > 0) return directTags

  const profileTags = getTagNames(getTagProfile(user)?.reviewDomains)
  if (profileTags.length > 0) return profileTags

  return getTagNames(user?.expertTags)
}

export const getUserDisplayTagLabels = (user: any) => {
  const roles = user?.roles || []
  if (roles.includes('ROLE_STUDENT')) {
    return getUserCapabilityLabels(user)
  }
  const reviewDomains = getUserReviewDomainLabels(user)
  if (reviewDomains.length > 0) return reviewDomains
  return getUserCapabilityLabels(user)
}

export const getVerifiedTagNameSet = (user: any): Set<string> => {
  const profile = getTagProfile(user)
  if (!profile) {
    return new Set<string>((user?.verifiedTags || []).map((tag: string) => tag.toLowerCase()))
  }

  const names = new Set<string>()
  const tagById = new Map<number, string>()

  for (const fact of profile.facts || []) {
    if (fact?.tag?.id && fact.tag?.name) {
      tagById.set(fact.tag.id, fact.tag.name.toLowerCase())
    }
    if (fact?.verified && fact?.tag?.name) {
      names.add(fact.tag.name.toLowerCase())
    }
  }

  for (const id of profile.verifiedCapabilityIds || []) {
    const tagName = tagById.get(id)
    if (tagName) names.add(tagName)
  }

  return names
}
