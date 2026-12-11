<script setup lang="ts">
import { ref, watch, computed } from 'vue'
import { getUserCard } from '@/api/user'
import { sendFriendRequest } from '@/api/friend'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ElMessage, ElMessageBox } from 'element-plus'
import { User, Message, Plus, School, Reading, Management, Medal } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import { getRoleColorClass, getAvatarUrl, getUserDisplayName } from '@/utils/user'
import { getUserDisplayTagLabels, getVerifiedTagNameSet } from '@/utils/tagProfile'
import FormPanel from '@/components/ui/FormPanel.vue'
import StatusBadge from '@/components/ui/StatusBadge.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import VerifiedTagList from '@/components/ui/VerifiedTagList.vue'

const props = defineProps<{
    modelValue: boolean
    userId: string | null
}>()

const emit = defineEmits(['update:modelValue'])

const { t } = useI18n()
const router = useRouter()
const authStore = useAuthStore()

const visible = computed({
    get: () => props.modelValue,
    set: (val) => emit('update:modelValue', val)
})

const loading = ref(false)
const userInfo = ref<any>(null)

const isSelf = computed(() => authStore.user?.uid === props.userId)
const isStudent = computed(() => userInfo.value?.roles?.includes('ROLE_STUDENT'))
const isTeacher = computed(() => userInfo.value?.roles?.includes('ROLE_TEACHER'))

const roleColorClass = computed(() => {
  const roles = (isSelf.value ? authStore.user?.roles : userInfo.value?.roles) || []
  return getRoleColorClass(roles)
})

const fetchUserInfo = async () => {
    if (!props.userId) return
    loading.value = true
    try {
        const res = await getUserCard(props.userId) as any
        if (res && res.uid) {
            userInfo.value = res
        } else {
            console.error('User info returned but missing UID:', res)
            userInfo.value = null
        }
    } catch (e) {
        console.error(e)
    } finally {
        loading.value = false
    }
}

watch(() => props.userId, (newVal) => {
    if (newVal && props.modelValue) {
        fetchUserInfo()
    }
})

watch(() => props.modelValue, (newVal) => {
    if (newVal && props.userId) {
        fetchUserInfo()
    }
})

const handleAddFriend = async () => {
    try {
        const { value: message } = await ElMessageBox.prompt(
            t('friend.requestMessage'),
            t('friend.addFriend'),
            {
                confirmButtonText: t('common.confirm'),
                cancelButtonText: t('common.cancel'),
                inputValue: t('friend.requestIntroPrefix', { name: getUserDisplayName(authStore.user) }),
                inputPlaceholder: t('friend.messagePlaceholder')
            }
        )
        
        await sendFriendRequest(props.userId!, message)
        ElMessage.success(t('friend.requestSent'))
        if (userInfo.value) {
            userInfo.value.friendshipStatus = 'SENT'
        }
    } catch (e) {
        if (e === 'cancel') return
        console.error(e)
    }
}

const handleChat = () => {
    visible.value = false
    router.push({ name: 'chat', query: { targetId: props.userId } })
}

const displayAwards = computed(() => {
    if (!userInfo.value?.awardsHistory) return []
    return userInfo.value.awardsHistory.slice(0, 3)
})

const displayTags = computed(() => {
    if (!userInfo.value) return []
    return getUserDisplayTagLabels(userInfo.value)
})

const verifiedTagNames = computed(() => {
    return getVerifiedTagNameSet(userInfo.value)
})

const hasVerifiedProfile = computed(() => verifiedTagNames.value.size > 0)

const displayMeta = computed(() => {
    if (!userInfo.value) return []

    const items = []
    if (userInfo.value.college) {
        items.push({
            key: 'college',
            icon: School,
            text: userInfo.value.college
        })
    }

    if (isStudent.value && (userInfo.value.major || userInfo.value.grade)) {
        items.push({
            key: 'student',
            icon: Reading,
            text: `${userInfo.value.major || ''}${userInfo.value.major && userInfo.value.grade ? ' · ' : ''}${userInfo.value.grade || ''}`.trim()
        })
    }

    if (isTeacher.value && userInfo.value.title) {
        items.push({
            key: 'title',
            icon: Management,
            text: userInfo.value.title
        })
    }

    return items
})
</script>

<template>
    <el-dialog
        v-model="visible"
        :title="t('user.card')"
        width="400px"
        append-to-body
        destroy-on-close
    >
        <div v-loading="loading">
            <div v-if="userInfo" class="ui-dialog-stack user-card-dialog">
                <section class="user-card-dialog__hero">
                    <div class="user-card-dialog__halo"></div>
                    <el-avatar 
                        :size="84" 
                        :src="getAvatarUrl(isSelf ? authStore.user?.avatar : userInfo.avatar)" 
                        class="user-card-dialog__avatar !text-2xl"
                        :class="roleColorClass"
                    />

                    <div class="user-card-dialog__identity">
                        <h2 class="user-card-dialog__name">
                            {{ getUserDisplayName(userInfo) }}
                            <el-tooltip v-if="hasVerifiedProfile" :content="t('profile.verifiedSkill')">
                                <el-icon class="text-orange-500" :size="16"><Medal /></el-icon>
                            </el-tooltip>
                        </h2>
                        <p class="user-card-dialog__email">{{ userInfo.email }}</p>
                    </div>

                    <div class="user-card-dialog__roles">
                        <StatusBadge
                            v-for="role in userInfo.roles"
                            :key="role"
                            :label="t('roles.' + role.replace('ROLE_', '').toLowerCase())"
                            tone="primary"
                            variant="outline"
                            :dot="false"
                        />
                    </div>

                    <div v-if="displayMeta.length" class="user-card-dialog__meta">
                        <div v-for="item in displayMeta" :key="item.key" class="user-card-dialog__meta-item">
                            <el-icon :size="14"><component :is="item.icon" /></el-icon>
                            <span>{{ item.text }}</span>
                        </div>
                    </div>
                </section>

                <FormPanel v-if="displayTags.length">
                    <template #header>
                        <div>
                            <h3 class="ui-dialog-title">{{ isStudent ? t('profile.skillTags') : t('competition.expertTags') }}</h3>
                            <p class="ui-dialog-description">{{ t('profile.verifiedSkill') }}</p>
                        </div>
                    </template>
                    <VerifiedTagList :items="displayTags" :verified-names="verifiedTagNames" />
                </FormPanel>

                <FormPanel v-if="userInfo.introduction">
                    <template #header>
                        <div>
                            <h3 class="ui-dialog-title">{{ t('profile.introduction') }}</h3>
                            <p class="ui-dialog-description">{{ t('user.card') }}</p>
                        </div>
                    </template>
                    <p class="ui-dialog-quote">{{ userInfo.introduction }}</p>
                </FormPanel>

                <FormPanel v-if="displayAwards.length > 0">
                    <template #header>
                        <div>
                            <h3 class="ui-dialog-title">{{ t('user.awards') }}</h3>
                            <p class="ui-dialog-description">{{ displayAwards.length }}</p>
                        </div>
                    </template>
                    <div class="user-card-dialog__awards">
                        <div v-for="(award, index) in displayAwards" :key="index" class="user-card-dialog__award">
                            <el-icon class="text-amber-500" :size="14"><Medal /></el-icon>
                            <span>{{ award }}</span>
                        </div>
                    </div>
                </FormPanel>

                <div v-if="!isSelf" class="ui-dialog-actions user-card-dialog__actions">
                    <el-button 
                        v-if="userInfo.friendshipStatus === 'NONE'" 
                        type="primary" 
                        :icon="Plus"
                        @click="handleAddFriend"
                    >
                        {{ t('friend.add') }}
                    </el-button>
                    <el-button 
                        v-else-if="userInfo.friendshipStatus === 'SENT'" 
                        disabled
                    >
                        {{ t('friend.sent') }}
                    </el-button>
                     <el-button 
                        v-else-if="userInfo.friendshipStatus === 'PENDING'" 
                        disabled
                    >
                        {{ t('friend.pending') }}
                    </el-button>
                    <el-button 
                        type="success" 
                        :icon="Message"
                        @click="handleChat"
                    >
                        {{ t('friend.chat') }}
                    </el-button>
                </div>
            </div>
            <div v-else-if="!loading" class="py-8">
                <EmptyState :title="t('common.noData')" :description="t('user.card')" :icon="User" />
            </div>
        </div>
    </el-dialog>
</template>

<style scoped>
.user-card-dialog__hero {
  position: relative;
  overflow: hidden;
  padding: 28px 24px;
  border-radius: 24px;
  border: 1px solid rgba(129, 140, 248, 0.16);
  background:
    radial-gradient(circle at top right, rgba(88, 86, 233, 0.16), transparent 34%),
    linear-gradient(180deg, var(--ui-surface-strong) 0%, var(--ui-surface-soft) 100%);
  text-align: center;
}

.user-card-dialog__halo {
  position: absolute;
  top: -54px;
  left: 50%;
  width: 180px;
  height: 180px;
  transform: translateX(-50%);
  border-radius: 999px;
  background: rgba(88, 86, 233, 0.1);
  filter: blur(40px);
  pointer-events: none;
}

.user-card-dialog__avatar,
.user-card-dialog__identity,
.user-card-dialog__roles,
.user-card-dialog__meta {
  position: relative;
  z-index: 1;
}

.user-card-dialog__avatar {
  margin-bottom: 16px;
  border: 3px solid rgba(255, 255, 255, 0.82);
  box-shadow: 0 18px 36px rgba(15, 23, 42, 0.12);
}

.user-card-dialog__name {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  font-size: 1.4rem;
  line-height: 1.1;
  font-weight: 800;
  color: var(--ui-text);
}

.user-card-dialog__email {
  margin: 10px 0 0;
  color: var(--ui-text-soft);
  font-size: 0.92rem;
}

.user-card-dialog__roles {
  display: flex;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 18px;
}

.user-card-dialog__meta {
  display: grid;
  gap: 8px;
  margin-top: 18px;
}

.user-card-dialog__meta-item {
  display: inline-flex;
  justify-content: center;
  align-items: center;
  gap: 6px;
  color: var(--ui-text-muted);
  font-size: 0.84rem;
}


.user-card-dialog__awards {
  display: grid;
  gap: 10px;
}

.user-card-dialog__award {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 14px;
  border: 1px solid var(--ui-border);
  background: var(--ui-surface-soft);
  color: var(--ui-text-muted);
  font-size: 0.88rem;
}

.user-card-dialog__actions {
  justify-content: center;
}

@media (max-width: 640px) {
  .user-card-dialog__hero {
    padding: 24px 18px;
  }

  .user-card-dialog__actions {
    align-items: stretch;
  }
}
</style>
