import { defineStore } from 'pinia'
import type { Client } from '@stomp/stompjs'
import { useAuthStore } from './auth'
import { ElNotification } from 'element-plus'
import { ref } from 'vue'
import { getUserDisplayName } from '@/utils/user'
import i18n from '@/i18n'

export const useNotificationStore = defineStore('notification', () => {
  const stompClient = ref<Client | null>(null)
  const isConnected = ref(false)
  const isConnecting = ref(false)
  const authStore = useAuthStore()
  const translate = (key: string, params?: Record<string, unknown>) => String((i18n as any).global.t(key, params))

  const connect = async () => {
    if (stompClient.value || isConnecting.value || !authStore.user) return

    isConnecting.value = true
    try {
      const [{ Client }, { default: SockJS }] = await Promise.all([
        import('@stomp/stompjs'),
        import('sockjs-client')
      ])

      if (stompClient.value || !authStore.user) return

      const socket = new SockJS('/api/ws')
      const client = new Client({
        webSocketFactory: () => socket,
        connectHeaders: {
          'Authorization': `Bearer ${authStore.user?.token}`
        },
        debug: (str) => {
          console.log(str)
        },
        onConnect: () => {
          isConnected.value = true
          console.log('WebSocket Connected')

          // Subscribe to user-specific notifications
          // When using convertAndSendToUser, the destination to subscribe is /user/queue/notifications
          client.subscribe('/user/queue/notifications', (message) => {
            const notification = JSON.parse(message.body)
            showNotification(notification)
          })

          // Subscribe to real-time chat messages
          client.subscribe('/user/queue/chat', (message) => {
            const chatMessage = JSON.parse(message.body)
            handleChatMessage(chatMessage)
          })
        },
        onStompError: (frame) => {
          console.error('STOMP error', frame)
        },
        onDisconnect: () => {
          isConnected.value = false
          console.log('WebSocket Disconnected')
        }
      })

      stompClient.value = client
      client.activate()
    } catch (error) {
      console.error('Failed to initialize realtime notifications', error)
      isConnected.value = false
    } finally {
      isConnecting.value = false
    }
  }

  const disconnect = () => {
    if (stompClient.value) {
      stompClient.value.deactivate()
      stompClient.value = null
      isConnected.value = false
    }
  }

  const showNotification = (notification: any) => {
    // Show popup
    ElNotification({
      title: notification.title,
      message: notification.content,
      type: getNotificationType(notification.type),
      duration: 5000,
      position: 'top-right',
      onClick: () => {
        // We use the same jump logic as in App.vue
        // Since we don't have access to router directly in store easily without passing it,
        // we can dispatch another event that App.vue listens to, or use a global router instance.
        // The easiest way is to trigger the same logic in App.vue via the new-notification event
        // if we add a 'clicked' property or just rely on the user clicking the notification list.
        // Actually, the most robust way is to use the router from the store if possible.
        window.dispatchEvent(new CustomEvent('notification-click', { detail: notification }))
      }
    })

    // Emit event so App.vue can update its list
    window.dispatchEvent(new CustomEvent('new-notification', { detail: notification }))
  }

  const handleChatMessage = (message: any) => {
    // Dispatch event for ChatView to handle (increment unread count or append message)
    window.dispatchEvent(new CustomEvent('new-chat-message', { detail: message }))
    
    // Optional: Show a subtle notification if not on chat page
    if (window.location.pathname !== '/chat') {
      const senderName = getUserDisplayName(message.sender) || 'Someone'
      const isGroup = !!message.groupId
      const title = isGroup ? translate('notification.chatGroupTitle') : translate('notification.chatDirectTitle')
      const notificationMessage = translate('notification.chatMessageFrom', { name: senderName })
      
      ElNotification({
        title,
        message: notificationMessage,
        type: 'info',
        duration: 3000,
        position: 'top-right',
        onClick: () => {
          // Jump to chat page with the target selected
          const query = isGroup ? `?targetId=${message.groupId}&type=GROUP` : `?targetId=${message.sender.uid}&type=USER`
          window.location.href = `/chat${query}`
        }
      })
    }
  }

  const getNotificationType = (type: string) => {
    switch (type) {
      case 'REVIEW': return 'success'
      case 'TEAM_INVITATION':
      case 'TEAM_APPLICATION': return 'info'
      case 'SYSTEM': return 'warning'
      default: return 'info'
    }
  }

  return {
    isConnected,
    connect,
    disconnect
  }
})
