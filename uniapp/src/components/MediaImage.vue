<template>
  <image
    v-if="displaySrc"
    class="media-image"
    :src="displaySrc"
    :mode="mode"
    @click="$emit('click', $event)"
    @load="$emit('load', $event)"
    @error="$emit('error', $event)"
  />
</template>

<script setup lang="ts">
import { Capacitor, CapacitorCookies, CapacitorHttp } from "@capacitor/core";
import { onBeforeUnmount, ref, watch } from "vue";
import { resolveMediaUrl } from "@/services/media";
import { nativeCookieHeader } from "@/services/http";

const props = withDefaults(
  defineProps<{
    src?: string | null;
    mode?: "scaleToFill" | "aspectFit" | "aspectFill" | "widthFix" | "heightFix";
  }>(),
  { mode: "aspectFill" },
);
defineEmits<{
  click: [event: Event];
  load: [event: Event];
  error: [event: Event];
}>();

const displaySrc = ref("");
let objectUrl = "";

function isBackendOssUrl(url: string) {
  try {
    return new URL(url).pathname.replace(/^\/api(?=\/|$)/i, "").startsWith("/oss/");
  } catch (_) {
    return false;
  }
}

async function loadImage(value?: string | null) {
  if (objectUrl) {
    URL.revokeObjectURL(objectUrl);
    objectUrl = "";
  }
  const resolved = resolveMediaUrl(value);
  displaySrc.value = "";
  if (!resolved) return;

  if (!Capacitor.isNativePlatform() || !/^https?:\/\//i.test(resolved) || !isBackendOssUrl(resolved)) {
    displaySrc.value = resolved;
    return;
  }

  try {
    const cookies = await CapacitorCookies.getCookies({ url: resolved });
    const cookieHeader = Object.entries(cookies)
      .map(([key, cookieValue]) => `${key}=${cookieValue}`)
      .join("; ");
    const requestCookie = nativeCookieHeader() || cookieHeader;
    const response = await CapacitorHttp.request({
      url: resolved,
      method: "GET",
      headers: requestCookie ? { Cookie: requestCookie } : undefined,
      responseType: "arraybuffer",
      connectTimeout: 15000,
      readTimeout: 15000,
    });
    if (response.status >= 400 || response.data == null) {
      displaySrc.value = resolved;
      return;
    }
    const contentType =
      response.headers?.["content-type"] ||
      response.headers?.["Content-Type"] ||
      "image/jpeg";
    const encoded = String(response.data).replace(/^data:[^,]+,/, "");
    const binary = atob(encoded);
    const bytes = new Uint8Array(binary.length);
    for (let index = 0; index < binary.length; index += 1) {
      bytes[index] = binary.charCodeAt(index);
    }
    objectUrl = URL.createObjectURL(new Blob([bytes], { type: contentType }));
    displaySrc.value = objectUrl;
  } catch (_) {
    displaySrc.value = resolved;
  }
}

watch(() => props.src, loadImage, { immediate: true });
onBeforeUnmount(() => {
  if (objectUrl) URL.revokeObjectURL(objectUrl);
});
</script>

<style scoped>
.media-image {
  display: block;
  width: 100%;
  height: 100%;
}
</style>


