<template>
  <div class="login-page">
    <el-card class="login-card" shadow="always">
      <h2>个人投资记账系统</h2>
      <p class="sub">RBAC 权限管理 · 收支与交易记账</p>

      <el-form ref="formRef" :model="form" :rules="rules" @submit.prevent>
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="请输入账号" size="large" clearable />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            size="large"
            show-password
            @keyup.enter="onSubmit"
          />
        </el-form-item>
        <el-form-item prop="captchaCode">
          <div class="captcha-row">
            <el-input
              v-model="form.captchaCode"
              placeholder="请输入验证码"
              size="large"
              maxlength="4"
              clearable
              @keyup.enter="onSubmit"
            />
            <img
              v-if="captchaImage"
              :src="captchaImage"
              class="captcha-img"
              title="点击刷新验证码"
              alt="验证码"
              @click="loadCaptcha"
            />
            <div v-else class="captcha-img captcha-placeholder" @click="loadCaptcha">加载中</div>
          </div>
        </el-form-item>
        <el-button type="primary" size="large" class="submit" :loading="loading" @click="onSubmit">
          登 录
        </el-button>
      </el-form>

      <p class="hint">初始账号 admin / admin123</p>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'
import { getCaptcha } from '@/api/auth'

const router = useRouter()
const store = useUserStore()
const formRef = ref(null)
const loading = ref(false)
const captchaId = ref('')
const captchaImage = ref('')
const captchaLoading = ref(false)

const form = reactive({
  username: 'admin',
  password: 'admin123',
  captchaCode: ''
})

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

async function loadCaptcha() {
  if (captchaLoading.value) return
  captchaLoading.value = true
  try {
    const data = await getCaptcha()
    captchaId.value = data.captchaId
    captchaImage.value = data.image
    form.captchaCode = ''
  } catch (e) {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    captchaLoading.value = false
  }
}

onMounted(loadCaptcha)

async function onSubmit() {
  if (loading.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await store.login({
      username: form.username,
      password: form.password,
      captchaId: captchaId.value,
      captchaCode: form.captchaCode
    })
    ElMessage.success('登录成功')
    // 路由守卫会加载菜单并注册动态路由
    await router.replace('/')
  } catch (e) {
    // 登录失败（含验证码错误）：验证码一次性使用，刷新后重试
    await loadCaptcha()
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  position: relative;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  background:
    radial-gradient(900px 620px at 12% 18%, rgba(99, 102, 241, 0.55) 0%, transparent 60%),
    radial-gradient(820px 560px at 88% 82%, rgba(14, 116, 144, 0.5) 0%, transparent 58%),
    linear-gradient(160deg, #0b1220 0%, #111a2c 55%, #0d1524 100%);
}

.login-page::before,
.login-page::after {
  content: '';
  position: absolute;
  border-radius: 50%;
  filter: blur(70px);
  opacity: 0.55;
  pointer-events: none;
}

.login-page::before {
  width: 320px;
  height: 320px;
  top: -80px;
  right: 12%;
  background: #6366f1;
}

.login-page::after {
  width: 280px;
  height: 280px;
  bottom: -70px;
  left: 10%;
  background: #22d3ee;
}

.login-card {
  position: relative;
  z-index: 1;
  width: 400px;
  padding: 16px 20px 8px;
  border: 1px solid rgba(255, 255, 255, 0.65);
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.97);
  box-shadow: 0 30px 80px rgba(2, 6, 23, 0.5);
}

h2 {
  margin: 10px 0 6px;
  font-size: 21px;
  font-weight: 700;
  letter-spacing: 0.4px;
  text-align: center;
  background: linear-gradient(135deg, #4f46e5, #0e7490);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.sub {
  margin: 0 0 26px;
  font-size: 13px;
  color: var(--app-text-muted);
  text-align: center;
  letter-spacing: 0.2px;
}

.submit {
  width: 100%;
  height: 44px;
  margin-top: 4px;
  font-size: 15px;
  letter-spacing: 2px;
}

.hint {
  margin: 16px 0 8px;
  font-size: 12px;
  color: var(--app-text-muted);
  text-align: center;
}

.captcha-row {
  display: flex;
  gap: 10px;
  width: 100%;
}

.captcha-row :deep(.el-input) {
  flex: 1;
}

.captcha-img {
  width: 108px;
  height: 40px;
  border: 1px solid var(--app-border);
  border-radius: 8px;
  cursor: pointer;
  object-fit: cover;
  background: #f8f9fd;
}

.captcha-placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: var(--app-text-muted);
}
</style>
