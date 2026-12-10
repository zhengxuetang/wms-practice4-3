<template>
  <div class="login-page">
    <el-card class="login-card" shadow="always">
      <h2 class="login-title">压力仪表仓储管理系统</h2>
      <p class="login-subtitle">仓储与知识库一体化管理平台</p>

      <el-tabs v-model="loginTab" stretch @tab-change="handleTabChange">
        <el-tab-pane label="账号密码登录" name="password">
          <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @keyup.enter="handleLogin">
            <el-form-item label="用户名" prop="username">
              <el-input v-model="form.username" placeholder="请输入用户名" clearable />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input v-model="form.password" type="password" placeholder="请输入密码" show-password />
            </el-form-item>
            <el-button type="primary" :loading="loading" class="login-btn" @click="handleLogin">
              登 录
            </el-button>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="刷脸登录" name="face">
          <div class="face-box">
            <div class="video-wrap">
              <video ref="videoRef" autoplay playsinline muted class="face-video" />
              <div v-if="!cameraActive" class="video-mask">摄像头未开启</div>
            </div>
            <p class="face-tip">{{ faceNotice }}</p>
            <div class="face-actions">
              <el-button type="primary" :loading="faceLoading" @click="openFaceRecognition">
                {{ cameraActive ? '重新识别' : '开启摄像头刷脸登录' }}
              </el-button>
              <el-button v-if="cameraActive" @click="stopAllFace">停止</el-button>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { onBeforeUnmount, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { faceStatusApi, startLivenessApi, faceLoginApi } from '@/api/face'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const loginTab = ref('password')
const formRef = ref(null)
const loading = ref(false)
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

// ---------- 摄像头实时刷脸状态 ----------
const videoRef = ref(null)
const cameraActive = ref(false)
const faceLoading = ref(false)
const faceNotice = ref('点击下方按钮开启摄像头，正对镜头自动完成活体与人脸识别')

let mediaStream = null
let faceGeneration = 0
let faceRunning = false
let liveRequired = false
let challengeId = null
let challengeSeconds = 30
let pollTimer = null
let deadlineTimer = null
let abortController = null

function redirectAfterLogin() {
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
  router.replace(redirect)
}

async function handleLogin() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await userStore.login({ username: form.username.trim(), password: form.password })
    ElMessage.success('登录成功')
    redirectAfterLogin()
  } finally {
    loading.value = false
  }
}

function stopCamera() {
  if (mediaStream) {
    mediaStream.getTracks().forEach(t => t.stop())
    mediaStream = null
  }
  if (videoRef.value) {
    videoRef.value.srcObject = null
  }
  cameraActive.value = false
}

function stopRecognition() {
  faceGeneration++
  faceRunning = false
  challengeId = null
  clearTimeout(pollTimer)
  clearTimeout(deadlineTimer)
  if (abortController) {
    abortController.abort()
    abortController = null
  }
  faceLoading.value = false
}

function stopAllFace() {
  stopRecognition()
  stopCamera()
}

function captureFrame() {
  const video = videoRef.value
  if (!video || !video.videoWidth || !video.videoHeight) return null
  const canvas = document.createElement('canvas')
  canvas.width = video.videoWidth
  canvas.height = video.videoHeight
  const ctx = canvas.getContext('2d')
  ctx.drawImage(video, 0, 0, canvas.width, canvas.height)
  return canvas.toDataURL('image/jpeg', 0.85)
}

async function openFaceRecognition() {
  stopAllFace()
  const gen = faceGeneration
  faceNotice.value = '正在检查人脸识别服务状态…'
  try {
    const res = await faceStatusApi()
    if (gen !== faceGeneration) return
    const data = res.data || {}
    liveRequired = data.livenessEnabled === true
    if (liveRequired && data.livenessReady === false) {
      faceNotice.value = '活体模型未就绪，请使用账号密码登录。'
      return
    }
    challengeSeconds = data.challengeSeconds || 30
  } catch (_) {
    if (gen === faceGeneration) faceNotice.value = '无法获取人脸服务状态，请改用账号密码登录。'
    return
  }

  if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
    faceNotice.value = '当前浏览器不支持摄像头访问，请使用 localhost/HTTPS 或改用账号密码登录。'
    return
  }

  try {
    mediaStream = await navigator.mediaDevices.getUserMedia({
      video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 } },
      audio: false
    })
    if (gen !== faceGeneration) {
      stopCamera()
      return
    }
    if (videoRef.value) {
      videoRef.value.srcObject = mediaStream
    }
    cameraActive.value = true
    faceRunning = true
    faceNotice.value = '请正对镜头，摄像头就绪后会自动识别…'

    deadlineTimer = setTimeout(() => {
      if (gen !== faceGeneration) return
      stopAllFace()
      faceNotice.value = '识别已超时，请点击「重新识别」或使用账号密码登录。'
    }, challengeSeconds * 1000)

    recognizeLoop(gen)
  } catch (err) {
    stopAllFace()
    faceNotice.value = `无法开启摄像头：${err.message || '请检查浏览器摄像头权限'}`
  }
}

async function recognizeLoop(gen) {
  if (!faceRunning || gen !== faceGeneration) return
  const frame = captureFrame()
  if (!frame) {
    pollTimer = setTimeout(() => recognizeLoop(gen), 300)
    return
  }

  faceLoading.value = true
  abortController = new AbortController()
  try {
    const res = liveRequired && !challengeId
      ? await startLivenessApi(abortController.signal)
      : await faceLoginApi(frame, { challengeId, silent: true, signal: abortController.signal })

    if (gen !== faceGeneration || !faceRunning) return

    if (liveRequired && res.data && res.data.challengeId) {
      challengeId = res.data.challengeId
      faceNotice.value = res.data.instruction || '请自然看向摄像头…'
      pollTimer = setTimeout(() => recognizeLoop(gen), 350)
      return
    }

    const data = res.data || {}
    if (data.token) {
      stopAllFace()
      userStore.token = data.token
      userStore.userId = data.userId ?? null
      userStore.username = data.username || ''
      userStore.realName = data.realName || data.username || ''
      localStorage.setItem('wms_v3_token', data.token)
      ElMessage.success('刷脸登录成功')
      redirectAfterLogin()
      return
    }
  } catch (err) {
    if (gen !== faceGeneration || axios.isCancel(err)) return
    const status = err?.response?.status
    const body = err?.response?.data
    if (status === 401 && (!body?.data || body.data.retryable !== false)) {
      faceNotice.value = body?.message || '暂未匹配，请正对镜头，正在重试…'
    } else {
      stopAllFace()
      faceNotice.value = body?.message || err?.message || '识别失败，请点击重新识别'
      return
    }
  } finally {
    faceLoading.value = false
  }

  if (faceRunning && gen === faceGeneration) {
    pollTimer = setTimeout(() => recognizeLoop(gen), 800)
  }
}

function handleTabChange(name) {
  if (name === 'face') {
    openFaceRecognition()
  } else {
    stopAllFace()
  }
}

onBeforeUnmount(stopAllFace)
</script>

<style scoped lang="scss">
.login-page {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background-color: #ffffff;
  background-image:
    radial-gradient(circle at 18% 24%, rgba(125, 211, 252, 0.28) 0 3px, transparent 4px),
    radial-gradient(circle at 82% 20%, rgba(196, 181, 253, 0.3) 0 3px, transparent 4px),
    radial-gradient(circle at 76% 78%, rgba(110, 231, 183, 0.3) 0 3px, transparent 4px),
    radial-gradient(circle at 22% 76%, rgba(253, 186, 116, 0.28) 0 3px, transparent 4px),
    radial-gradient(circle at 50% 12%, rgba(147, 197, 253, 0.24) 0 2.5px, transparent 3.5px),
    radial-gradient(circle at 32% 88%, rgba(253, 164, 175, 0.24) 0 2.5px, transparent 3.5px);
}
.login-card {
  width: 420px;
  border-radius: 20px !important;
  border: 1px solid #eaedf2 !important;
  box-shadow: 0 12px 40px rgba(15, 23, 42, 0.06) !important;
  padding: 12px 10px;
  .login-title {
    margin: 0 0 6px;
    text-align: center;
    font-size: 21px;
    font-weight: 600;
    letter-spacing: -0.01em;
    color: #1f2328;
  }
  .login-subtitle {
    margin: 0 0 20px;
    text-align: center;
    font-size: 13px;
    color: #6b7280;
  }
  .login-btn {
    width: 100%;
    height: 42px;
    margin-top: 10px;
    font-size: 14px;
    background-color: #1f2328;
    border-color: #1f2328;
    &:hover {
      background-color: #323841;
      border-color: #323841;
    }
  }
  .face-box {
    padding-top: 6px;
    text-align: center;
  }
  .video-wrap {
    position: relative;
    width: 100%;
    height: 230px;
    background: #f3f5f8;
    border: 1px solid #eaedf2;
    border-radius: 14px;
    overflow: hidden;
    margin-bottom: 12px;
  }
  .face-video {
    width: 100%;
    height: 100%;
    object-fit: cover;
    transform: scaleX(-1);
  }
  .video-mask {
    position: absolute;
    inset: 0;
    display: flex;
    align-items: center;
    justify-content: center;
    color: #6b7280;
    font-size: 13px;
    background: rgba(243, 245, 248, 0.9);
  }
  .face-tip {
    font-size: 13px;
    color: #59636e;
    min-height: 20px;
    margin: 0 0 12px;
  }
  .face-actions {
    display: flex;
    justify-content: center;
    gap: 10px;
  }
}
</style>
