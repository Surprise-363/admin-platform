import type { Directive } from 'vue'
import { useUserStore } from '@/stores/user'

const perm: Directive = {
  mounted(el: HTMLElement, binding) {
    const store = useUserStore()
    const required = binding.value
    if (required && !store.perms.includes(required)) {
      el.parentNode?.removeChild(el)
    }
  }
}

export default perm