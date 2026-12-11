<script setup lang="ts">
import { computed } from 'vue'
import type { DomainWithCapabilities } from '@/api/tags'

type Primitive = string | number

const props = withDefaults(defineProps<{
  domainMappings: DomainWithCapabilities[]
  placeholder?: string
  multiple?: boolean
  disabled?: boolean
  clearable?: boolean
  filterable?: boolean
  maxCollapseTags?: number
}>(), {
  placeholder: '',
  multiple: true,
  disabled: false,
  clearable: true,
  filterable: true,
  maxCollapseTags: 3
})

const model = defineModel<Primitive[] | Primitive | null>()

const options = computed(() => props.domainMappings
  .map(mapping => ({
    value: mapping.domain.id,
    label: mapping.domain.name,
    children: (mapping.capabilities || []).map(capability => ({
      value: capability.id,
      label: capability.name
    }))
  }))
  .filter(option => option.children.length > 0))

const cascaderProps = computed(() => ({
  multiple: props.multiple,
  emitPath: false,
  checkStrictly: false,
  value: 'value',
  label: 'label',
  children: 'children'
}))
</script>

<template>
  <el-cascader
    v-model="model"
    :options="options"
    :props="cascaderProps"
    :placeholder="placeholder"
    :disabled="disabled"
    :clearable="clearable"
    :filterable="filterable"
    :show-all-levels="false"
    collapse-tags
    collapse-tags-tooltip
    :max-collapse-tags="maxCollapseTags"
    class="w-full capability-domain-picker"
  />
</template>
