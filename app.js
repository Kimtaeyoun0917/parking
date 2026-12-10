'use strict';

/* ===== 저장 키 ===== */
const SPOT_KEY = 'parking-spot';
const HISTORY_KEY = 'parking-history';
const BT_DEVICE_KEY = 'parking-bt-device';
const MAX_HISTORY = 20;
const DEFAULT_CENTER = [36.3504, 127.3845]; // 대전

/* ===== DOM ===== */
const spotEmpty = document.getElementById('spotEmpty');
const spotDetail = document.getElementById('spotDetail');
const spotAddress = document.getElementById('spotAddress');
const spotLat = document.getElementById('spotLat');
const spotLng = document.getElementById('spotLng');
const spotTime = document.getElementById('spotTime');
const spotSource = document.getElementById('spotSource');
const saveNowBtn = document.getElementById('saveNowBtn');
const copyCoordsBtn = document.getElementById('copyCoordsBtn');
const navigateBtn = document.getElementById('navigateBtn');
const myLocationBtn = document.getElementById('myLocationBtn');
const manualForm = document.getElementById('manualForm');
const manualLat = document.getElementById('manualLat');
const manualLng = document.getElementById('manualLng');
const manualMsg = document.getElementById('manualMsg');
const historyList = document.getElementById('historyList');
const historyEmpty = document.getElementById('historyEmpty');
const btDeviceName = document.getElementById('btDeviceName');
const btPickBtn = document.getElementById('btPickBtn');
const btClearBtn = document.getElementById('btClearBtn');
const btMsg = document.getElementById('btMsg');
const batteryGuideBtn = document.getElementById('batteryGuideBtn');
const installBtn = document.getElementById('installBtn');

/* ===== 지도 ===== */
const map = L.map('map').setView(DEFAULT_CENTER, 15);
L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
  maxZoom: 19,
  attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
}).addTo(map);

let spotMarker = null;
let myMarker = null;

function showSpotOnMap(spot) {
  if (spotMarker) map.removeLayer(spotMarker);
  spotMarker = L.marker([spot.lat, spot.lng]).addTo(map);
  spotMarker.bindPopup(`<strong>${escapeHtml(spot.address || '주차 위치')}</strong><br>${spot.lat.toFixed(6)}, ${spot.lng.toFixed(6)}<br>${formatTime(spot.time)}`);
  map.setView([spot.lat, spot.lng], 16);
}

function escapeHtml(text) {
  return String(text).replace(/[&<>"']/g, (c) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  }[c]));
}

function formatTime(iso) {
  const d = new Date(iso);
  return d.toLocaleString('ko-KR', {
    year: 'numeric', month: 'long', day: 'numeric',
    weekday: 'short', hour: '2-digit', minute: '2-digit',
  });
}

/* ===== 저장소 ===== */
function loadSpot() {
  try {
    return JSON.parse(localStorage.getItem(SPOT_KEY) || 'null');
  } catch (e) {
    return null;
  }
}

function loadHistory() {
  try {
    const list = JSON.parse(localStorage.getItem(HISTORY_KEY) || '[]');
    return Array.isArray(list) ? list : [];
  } catch (e) {
    return [];
  }
}

function saveHistory(list) {
  localStorage.setItem(HISTORY_KEY, JSON.stringify(list.slice(0, MAX_HISTORY)));
}

async function reverseGeocode(lat, lng) {
  try {
    const res = await fetch(
      `https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${lat}&lon=${lng}&accept-language=ko`,
      { headers: { 'Accept': 'application/json' } }
    );
    if (!res.ok) return null;
    const data = await res.json();
    return data.display_name || null;
  } catch (e) {
    return null;
  }
}

async function saveSpot(lat, lng, source) {
  const address = await reverseGeocode(lat, lng);
  const spot = {
    lat,
    lng,
    time: new Date().toISOString(),
    address: address || '주소 확인 불가',
    source,
  };
  localStorage.setItem(SPOT_KEY, JSON.stringify(spot));
  const history = loadHistory();
  history.unshift(spot);
  saveHistory(history);
  renderSpot();
  renderHistory();
  showSpotOnMap(spot);
  return spot;
}

/* ===== 화면 그리기 ===== */
function renderSpot() {
  const spot = loadSpot();
  if (!spot) {
    spotEmpty.hidden = false;
    spotDetail.hidden = true;
    return;
  }
  spotEmpty.hidden = true;
  spotDetail.hidden = false;
  spotAddress.textContent = spot.address || '주소 확인 불가';
  spotLat.textContent = spot.lat.toFixed(6);
  spotLng.textContent = spot.lng.toFixed(6);
  spotTime.textContent = formatTime(spot.time);
  spotSource.textContent = spot.source || '수동 저장';
  manualLat.value = spot.lat.toFixed(6);
  manualLng.value = spot.lng.toFixed(6);
}

function renderHistory() {
  const history = loadHistory();
  historyList.innerHTML = '';
  historyEmpty.hidden = history.length > 0;
  history.forEach((spot, index) => {
    const li = document.createElement('li');
    const info = document.createElement('div');
    info.className = 'info';
    const addr = document.createElement('div');
    addr.className = 'addr';
    addr.textContent = spot.address || '주소 확인 불가';
    const meta = document.createElement('div');
    meta.className = 'meta';
    meta.textContent = `${spot.lat.toFixed(5)}, ${spot.lng.toFixed(5)} · ${formatTime(spot.time)}`;
    info.appendChild(addr);
    info.appendChild(meta);
    const del = document.createElement('button');
    del.className = 'del';
    del.textContent = '×';
    del.setAttribute('aria-label', '기록 삭제');
    del.addEventListener('click', (e) => {
      e.stopPropagation();
      const next = loadHistory();
      next.splice(index, 1);
      saveHistory(next);
      renderHistory();
    });
    li.appendChild(info);
    li.appendChild(del);
    li.addEventListener('click', () => {
      showSpotOnMap(spot);
      spotMarker.openPopup();
      window.scrollTo({ top: 0, behavior: 'smooth' });
    });
    historyList.appendChild(li);
  });
}

function renderBtDevice() {
  let name = null;
  try {
    name = JSON.parse(localStorage.getItem(BT_DEVICE_KEY) || 'null');
  } catch (e) {
    name = null;
  }
  btDeviceName.textContent = name || '없음';
}

function setMsg(el, text, kind) {
  el.textContent = text;
  el.className = 'msg' + (kind ? ' ' + kind : '');
}

/* ===== 현재 위치 저장 ===== */
function getPosition() {
  return new Promise((resolve, reject) => {
    if (!('geolocation' in navigator)) {
      reject(new Error('이 기기에서는 위치 확인을 지원하지 않아요.'));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => resolve(pos.coords),
      (err) => {
        if (err.code === err.PERMISSION_DENIED) {
          reject(new Error('위치 권한이 없어요. 브라우저 설정에서 위치 접근을 허용해 주세요.'));
        } else if (err.code === err.TIMEOUT) {
          reject(new Error('위치를 가져오는 데 시간이 너무 오래 걸렸어요. 다시 시도해 주세요.'));
        } else {
          reject(new Error('위치를 확인할 수 없어요. GPS가 켜져 있는지 확인해 주세요.'));
        }
      },
      { enableHighAccuracy: true, timeout: 15000, maximumAge: 30000 }
    );
  });
}

saveNowBtn.addEventListener('click', async () => {
  saveNowBtn.disabled = true;
  saveNowBtn.textContent = '위치 확인 중…';
  try {
    const coords = await getPosition();
    await saveSpot(coords.latitude, coords.longitude, '수동 저장');
    setMsg(manualMsg, '주차 위치를 저장했어요.', 'ok');
  } catch (e) {
    setMsg(manualMsg, e.message, 'err');
  } finally {
    saveNowBtn.disabled = false;
    saveNowBtn.textContent = '지금 이곳에 주차 저장';
  }
});

myLocationBtn.addEventListener('click', async () => {
  try {
    const coords = await getPosition();
    if (myMarker) map.removeLayer(myMarker);
    myMarker = L.circleMarker([coords.latitude, coords.longitude], {
      radius: 8, color: '#0b5fff', fillColor: '#0b5fff', fillOpacity: 0.9,
    }).addTo(map);
    map.setView([coords.latitude, coords.longitude], 16);
  } catch (e) {
    setMsg(manualMsg, e.message, 'err');
  }
});

/* ===== 좌표 복사 / 길찾기 ===== */
copyCoordsBtn.addEventListener('click', async () => {
  const spot = loadSpot();
  if (!spot) return;
  const text = `${spot.lat.toFixed(6)}, ${spot.lng.toFixed(6)}`;
  try {
    await navigator.clipboard.writeText(text);
    setMsg(manualMsg, `좌표를 복사했어요: ${text}`, 'ok');
  } catch (e) {
    setMsg(manualMsg, `복사에 실패했어요. 좌표: ${text}`, 'err');
  }
});

navigateBtn.addEventListener('click', () => {
  const spot = loadSpot();
  if (!spot) return;
  const url = `https://www.google.com/maps/dir/?api=1&destination=${spot.lat},${spot.lng}`;
  window.open(url, '_blank');
});

/* ===== 수동 좌표 입력 ===== */
manualForm.addEventListener('submit', async (e) => {
  e.preventDefault();
  const lat = Number(manualLat.value);
  const lng = Number(manualLng.value);
  if (!Number.isFinite(lat) || lat < -90 || lat > 90) {
    setMsg(manualMsg, '위도는 -90부터 90 사이로 입력해 주세요.', 'err');
    return;
  }
  if (!Number.isFinite(lng) || lng < -180 || lng > 180) {
    setMsg(manualMsg, '경도는 -180부터 180 사이로 입력해 주세요.', 'err');
    return;
  }
  await saveSpot(lat, lng, '좌표 직접 입력');
  setMsg(manualMsg, '입력한 좌표로 주차 위치를 저장했어요.', 'ok');
});

/* ===== 블루투스 기기 선택 (Web Bluetooth, 페이지가 열려 있을 때만) ===== */
btPickBtn.addEventListener('click', async () => {
  if (!('bluetooth' in navigator)) {
    setMsg(btMsg, '이 브라우저에서는 블루투스 선택을 지원하지 않아요. 안드로이드 앱에서 기기를 선택해 주세요.', 'err');
    return;
  }
  try {
    const device = await navigator.bluetooth.requestDevice({ acceptAllDevices: true });
    localStorage.setItem(BT_DEVICE_KEY, JSON.stringify(device.name || device.id));
    renderBtDevice();
    setMsg(btMsg, `"${device.name || device.id}" 기기를 선택했어요. 자동 저장은 안드로이드 앱에서 동작해요.`, 'ok');
  } catch (e) {
    if (e && e.name === 'NotFoundError') {
      setMsg(btMsg, '기기 선택을 취소했어요.', '');
    } else {
      setMsg(btMsg, '블루투스 기기를 선택하지 못했어요. 블루투스가 켜져 있는지 확인해 주세요.', 'err');
    }
  }
});

btClearBtn.addEventListener('click', () => {
  localStorage.removeItem(BT_DEVICE_KEY);
  renderBtDevice();
  setMsg(btMsg, '선택한 기기를 해제했어요.', '');
});

/* ===== 배터리 최적화 안내 ===== */
batteryGuideBtn.addEventListener('click', () => {
  alert('배터리 최적화 예외 설정 방법\n\n1. 안드로이드 설정 앱을 엽니다.\n2. 앱 → 주차 위치로 들어갑니다.\n3. 배터리 → 제한 없음을 선택합니다.\n\n안드로이드 앱에서는 이 화면을 버튼 하나로 바로 열 수 있어요.');
});

/* ===== PWA 설치 버튼 ===== */
let deferredPrompt = null;
window.addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault();
  deferredPrompt = e;
  installBtn.hidden = false;
});

installBtn.addEventListener('click', async () => {
  if (!deferredPrompt) return;
  deferredPrompt.prompt();
  await deferredPrompt.userChoice;
  deferredPrompt = null;
  installBtn.hidden = true;
});

/* ===== 초기 화면 ===== */
renderSpot();
renderHistory();
renderBtDevice();
const savedSpot = loadSpot();
if (savedSpot) {
  showSpotOnMap(savedSpot);
} else {
  getPosition()
    .then((coords) => map.setView([coords.latitude, coords.longitude], 15))
    .catch(() => {});
}
