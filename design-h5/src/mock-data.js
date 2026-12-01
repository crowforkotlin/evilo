export const kinds = [
  { id: 'manga', label: '漫画', icon: 'book', units: 6, unit: '页' },
  { id: 'novel', label: '小说', icon: 'novel', units: 4, unit: '节' },
  { id: 'anime', label: '番剧', icon: 'anime' },
  { id: 'film', label: '影视剧', icon: 'film' },
]

export const defaultKind = kinds[0].id
export const allKinds = { id: 'all', label: '全部' }
export const readingKinds = kinds.filter((kind) => kind.units)

export const tabs = [
  { id: 'browse', label: '浏览', icon: 'browse' },
  { id: 'history', label: '历史', icon: 'history' },
  { id: 'favorites', label: '收藏', icon: 'bookmark' },
  { id: 'more', label: '更多', icon: 'more' },
]

export const initialSources = [
  { id: 'reading', name: '阅读示例源', url: 'https://reading.example/plugins.json', enabled: true, allowHttp: false },
  { id: 'video', name: '视频示例源', url: 'https://video.example/plugins.json', enabled: true, allowHttp: false },
]

export const plugins = [
  {
    id: 'paper-moon', name: '纸月漫画', source: 'reading', kinds: ['manga'], mark: '月', tone: 'indigo',
    publisher: '纸月工作室', description: '连载漫画与独立短篇。', releases: ['1.3.0', '1.2.0'],
    catalogTags: ['剧情', '日常', '悬疑'], catalogAction: '作品排序',
  },
  { id: 'parallel', name: '平行书库', source: 'reading', kinds: ['manga', 'novel'], mark: '平', tone: 'sand', publisher: '平行编辑部', description: '漫画与故事的合集。', releases: ['1.1.0'] },
  { id: 'lantern', name: '提灯文库', source: 'reading', kinds: ['novel'], mark: '灯', tone: 'green', publisher: '提灯文库', description: '原创小说与旅行札记。', releases: ['1.0.0'] },
  { id: 'lightframe', name: '光帧片库', source: 'video', kinds: ['anime', 'film'], mark: '光', tone: 'blue', publisher: '光帧放映社', description: '动画剧集与独立电影。', releases: ['1.2.0'] },
  { id: 'sunday', name: '周日放映室', source: 'video', kinds: ['film'], mark: '映', tone: 'rose', publisher: '周日影像', description: '剧情短片与纪录片。', releases: ['1.1.0', '1.0.0'], thirdParty: true },
]

export const initialInstallations = { 'paper-moon': '1.2.0', parallel: '1.1.0', lantern: '1.0.0', lightframe: '1.2.0' }

export const works = [
  {
    id: 'moon-platform', plugin: 'paper-moon', kind: 'manga', title: '月台以外', author: '陆未',
    art: 'moon', colors: ['#202944', '#F4CA8F', '#90B4C1'],
    description: '末班列车停在了线路图上没有的一站。值夜的实习站务员决定跟着一张手写车票，找出消失的那条支线。',
    tags: ['剧情', '悬疑'],
    chapters: ['末班车', '消失的站名', '第七站', '返程车票'],
  },
  {
    id: 'summer-circuit', plugin: 'paper-moon', kind: 'manga', title: '夏日回路', author: '听潮',
    art: 'canal', colors: ['#214940', '#E6D390', '#91BFA3'],
    description: '两个朋友沿河骑行，试着用一台只能录十秒的旧录音机收集整个夏天。',
    tags: ['日常'],
    chapters: ['沿河而行', '十秒钟', '橘子汽水'],
  },
  {
    id: 'lost-letter', plugin: 'paper-moon', kind: 'manga', title: '失物招领处的信，请在这场雪结束前寄出', author: '白砂',
    art: null,
    description: '失物招领处留着一封没有地址的信，柜台新来的管理员只有下雪的这几天可以找到收件人。',
    tags: ['剧情'],
    chapters: ['第三个抽屉', '雪落之前', '收件人'],
  },
  {
    id: 'map-room', plugin: 'parallel', kind: 'manga', title: '地图室来信', author: '方尺',
    art: 'tower', colors: ['#453148', '#F0BEAD', '#A58FC2'],
    description: '一张每到午夜才出现的地图，画出了城里从来没人走过的路。',
    chapters: ['一扇小窗', '空白的街区', '重画'],
  },
  {
    id: 'sea-files', plugin: 'parallel', kind: 'novel', title: '海风档案', author: '林见海',
    art: 'sea', colors: ['#225168', '#EEDCB1', '#82C0BC'],
    description: '在即将撤站的海岸气象站，值班员开始整理三十年来从未寄出的观测札记。',
    chapters: ['今晚没有雨', '潮汐观测站', '沿岸来信', '最后一次读数'],
  },
  {
    id: 'north-lantern', plugin: 'lantern', kind: 'novel', title: '纸灯往北', author: '纪野',
    art: 'tower', colors: ['#472E31', '#FFC98C', '#E38969'],
    description: '一间只在冬天开门的修灯铺，向每位客人索取一个关于远方的故事。',
    chapters: ['门口的灯', '第一阵北风', '远方的名字'],
  },
  {
    id: 'river-notes', plugin: 'lantern', kind: 'novel', title: '沿河的笔记', author: '',
    art: 'canal', colors: ['#352E26', '#F2C78F', '#AF9D79'],
    description: '一册从渡口捡来的手记，记录了沿河十二座小镇的早晨。',
    chapters: ['渡口', '第一个早晨', '河流的南岸'],
  },
  {
    id: 'after-orbit', plugin: 'lightframe', kind: 'anime', title: '轨道之后', author: '光帧制片组',
    art: 'orbit', colors: ['#262B4A', '#F9D0A9', '#AFB8EA'],
    description: '空间站换班的最后一周，一组见习工程师接收到一条没有发送地址的调度指令。',
    chapters: ['换班', '讯号', '轨道之后'],
  },
  {
    id: 'late-rain', plugin: 'lightframe', kind: 'film', title: '十一点的雨', author: '陈霁',
    art: 'rain', colors: ['#1D3437', '#FFC629', '#6C9D98'],
    description: '深夜的候车亭，两个人因一场没有预报的雨走错了回家的路。',
    chapters: ['正片'],
  },
  {
    id: 'sunday-screen', plugin: 'sunday', kind: 'film', title: '周日放映厅', author: '周日影像',
    art: 'rain', colors: ['#392736', '#FAAB85', '#B97897'],
    description: '老电影院歇业前的最后一场，一个社区用各自拍的短片代替了原定的电影。',
    chapters: ['正片'],
  },
]

export const initialFavorites = ['moon-platform', 'sea-files', 'north-lantern', 'after-orbit', 'late-rain']

export const initialProgress = {
  'moon-platform': { cursor: 14, updatedAt: Date.parse('2025-05-18T13:36:00Z') },
  'sea-files': { cursor: 5, updatedAt: Date.parse('2025-05-18T11:15:00Z') },
  'summer-circuit': { cursor: 7, updatedAt: Date.parse('2025-05-17T12:40:00Z') },
}

export const kindById = (id) => kinds.find((kind) => kind.id === id)
export const pluginById = (id) => plugins.find((plugin) => plugin.id === id)
export const workById = (id) => works.find((work) => work.id === id)
export const isReadable = (work) => Boolean(kindById(work?.kind)?.units)
export const workTags = (work) => work.tags ?? []

export function chapterGroups(work) {
  const main = work.chapters.map((title, index) => ({ title, index }))
  if (work.id === 'moon-platform') {
    return [{ label: '正篇', chapters: main.slice(0, -1) }, { label: '番外', chapters: main.slice(-1) }]
  }
  return [{ label: '全部', chapters: main }]
}

export function readingPosition(work, cursor) {
  const { units, unit } = kindById(work.kind)
  const chapter = Math.floor(cursor / units)
  return {
    chapter,
    chapterTitle: work.chapters[chapter],
    label: `第 ${chapter + 1} 章 · 第 ${cursor % units + 1} ${unit}`,
    limit: work.chapters.length * units,
    unit,
  }
}
