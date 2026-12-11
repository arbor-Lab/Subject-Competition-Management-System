import type { DomainWithCapabilities } from '@/api/tags'

const STAR_SUFFIX_REGEX = /_(one|two|three|no)_star$/i

type PredefinedTagGroup = {
  key: string
  domain: string
  legacyDomains: string[]
  tags: string[]
}

export type RadarCategory = {
  name: string
  domain: string
  legacyDomains: string[]
  tags: string[]
}

const predefinedTagGroups: ReadonlyArray<PredefinedTagGroup> = [
  {
    key: 'ai',
    domain: '智能应用',
    legacyDomains: ['人工智能', 'Artificial Intelligence'],
    tags: ['人工智能基础', '机器学习', '深度学习', '计算机视觉', '自然语言处理', '强化学习', '神经网络', '大模型', '提示词工程', '智能体开发', '模型微调', '模型部署', 'PyTorch', 'TensorFlow', 'OpenCV', 'Scikit-learn', '数据挖掘']
  },
  {
    key: 'dev',
    domain: '软件开发',
    legacyDomains: ['软件工程', 'Software Engineering'],
    tags: ['Java', 'Spring Boot', 'Spring Cloud', 'MyBatis', 'MySQL', 'Redis', 'Docker', 'Kubernetes', '微服务', '系统架构', '全栈开发', '前端工程化', 'Vue3', 'React', 'TypeScript', 'Node.js', 'Go', 'Python', '软件测试', '敏捷开发', 'CI/CD', 'Git', 'API设计']
  },
  {
    key: 'data',
    domain: '数据分析',
    legacyDomains: ['数据科学', 'Data Science'],
    tags: ['数据分析', '统计学', '数据可视化', '数据清洗', '数据仓库', 'ETL', '商业分析', 'A/B测试', 'Pandas', 'NumPy', 'Tableau', 'PowerBI', 'ECharts', 'SQL分析', 'R语言', '时间序列分析']
  },
  {
    key: 'security',
    domain: '网络安全',
    legacyDomains: ['网络安全', 'Cybersecurity'],
    tags: ['Web安全', '渗透测试', '逆向工程', '加密算法', '密码协议', '安全审计', '攻防演练', 'CTF', '漏洞分析', '取证分析', '区块链安全', '智能合约', '零信任架构', '安全运维']
  },
  {
    key: 'embedded',
    domain: '嵌入电子',
    legacyDomains: ['电子设计', 'Electronic Design'],
    tags: ['单片机', 'STM32', '51单片机', 'FPGA', 'Verilog', '嵌入式C', '嵌入式Linux', '电路设计', 'PCB设计', 'Altium Designer', '硬件调试', '电机驱动', 'RTOS', 'Arduino', '树莓派']
  },
  {
    key: 'iot',
    domain: '智能物联',
    legacyDomains: [],
    tags: ['物联网', '传感器', 'MQTT', '边缘计算', '无线通信', 'LoRa', 'ZigBee', '嵌入式网关', '数据采集', '智能终端', '设备联调', '云端接入', '数字孪生']
  },
  {
    key: 'robotics',
    domain: '自动化',
    legacyDomains: [],
    tags: ['机器人控制', 'ROS', '运动规划', '机器视觉', '控制算法', 'PLC', '自动化产线', '路径规划', 'SLAM', '伺服控制', '机械臂', '人机协作']
  },
  {
    key: 'math',
    domain: '数模算法',
    legacyDomains: ['数学建模', 'Math Modeling'],
    tags: ['算法设计', '数据结构', '数学建模', 'MATLAB', 'Lingo', 'SPSS', '线性规划', '组合优化', '概率统计', '数值分析', '微分方程', '图论', '启发式算法', '蒙特卡洛模拟', '运筹学', '动态规划']
  },
  {
    key: 'mobile',
    domain: '移动交互',
    legacyDomains: [],
    tags: ['Android', 'HarmonyOS', 'Flutter', 'Uni-app', '小程序开发', '交互设计', 'UI设计', 'UX设计', '原型设计', '用户研究', '前端动画', '多端适配', 'Figma']
  },
  {
    key: 'creative',
    domain: '创意运营',
    legacyDomains: ['艺术设计', 'Art & Design', '创新创业', 'Innovation & Business'],
    tags: ['平面设计', '视觉传达', '创意设计', '品牌设计', '用户研究', '服务设计', '产品策划', '需求分析', '项目管理', '团队协作', '路演汇报', '运营策略', '品牌传播', 'Photoshop', 'Illustrator', 'Figma', 'After Effects', '动效设计', '新媒体创作']
  },
  {
    key: 'finance',
    domain: '商务分析',
    legacyDomains: [],
    tags: ['财务分析', '商业计划书', '市场调研', '竞品分析', '商业分析', '营销策略', '盈利模式', '商业模式设计', '投融资', '运营策略', '消费者洞察', '供应链分析']
  },
  {
    key: 'education',
    domain: '教育传播',
    legacyDomains: [],
    tags: ['课程设计', '教学设计', '教育评估', '学术写作', '科普传播', '文档写作', '用户研究', '流程设计']
  },
  {
    key: 'culture',
    domain: '文化创意',
    legacyDomains: [],
    tags: ['文案策划', '新媒体创作', '脚本写作', '跨文化传播', '文化策展', '视觉传达', '视频剪辑', '多媒体制作']
  },
  {
    key: 'public',
    domain: '公共服务',
    legacyDomains: [],
    tags: ['公共政策分析', '社会调查', '社区治理', '公益项目管理', '心理支持', '项目管理', '资源统筹']
  },
  {
    key: 'health',
    domain: '医健服务',
    legacyDomains: [],
    tags: ['医学数据分析', '健康管理', '康复方案设计', '生物信息分析', '公共卫生', '数据分析']
  },
  {
    key: 'agri',
    domain: '农业生态',
    legacyDomains: [],
    tags: ['智慧农业', '食品研发', '农产品品牌运营', '生态监测', '乡村规划', '数据采集']
  },
  {
    key: 'law',
    domain: '法务合规',
    legacyDomains: [],
    tags: ['合规审查', '知识产权', '数据合规', '法律检索', '合同管理']
  }
]

export const tagTranslations: Record<string, string> = {
  '人工智能': 'Artificial Intelligence',
  '软件工程': 'Software Engineering',
  '数据科学': 'Data Science',
  '网络安全': 'Cybersecurity',
  '电子设计': 'Electronic Design',
  '艺术设计': 'Art & Design',
  '创新创业': 'Innovation & Business',
  '智能应用': 'AI Applications',
  '软件开发': 'Software Development',
  '数据分析': 'Data Analytics',
  '嵌入电子': 'Embedded Electronics',
  '智能物联': 'Smart IoT',
  '自动化': 'Automation',
  '数模算法': 'Algorithm Modeling',
  '移动交互': 'Mobile Interaction',
  '创意运营': 'Creative Operations',
  '商务分析': 'Business Analytics',
  '教育传播': 'Education Communication',
  '文化创意': 'Cultural Creativity',
  '公共服务': 'Public Service',
  '医健服务': 'Health Services',
  '农业生态': 'Agri Ecology',
  '法务合规': 'Legal Compliance',
  '人工智能与大模型应用': 'AI and Large Model Applications',
  '软件工程与全栈开发': 'Software Engineering and Full-Stack Development',
  '数据科学与商业智能': 'Data Science and Business Intelligence',
  '网络安全与密码技术': 'Cybersecurity and Cryptography',
  '电子设计与嵌入式系统': 'Electronic Design and Embedded Systems',
  '物联网与智能感知': 'IoT and Intelligent Sensing',
  '机器人与自动化控制': 'Robotics and Automation Control',
  '算法设计与数学建模': 'Algorithm Design and Mathematical Modeling',
  '移动应用与交互体验': 'Mobile Applications and Interaction Design',
  '数字媒体与视觉设计': 'Digital Media and Visual Design',
  '产品策划与项目管理': 'Product Planning and Project Management',
  '创新创业与商业运营': 'Innovation, Entrepreneurship and Business Operations',

  '人工智能基础': 'AI Fundamentals',
  '机器学习': 'Machine Learning',
  '深度学习': 'Deep Learning',
  '计算机视觉': 'Computer Vision',
  '自然语言处理': 'Natural Language Processing',
  '强化学习': 'Reinforcement Learning',
  '神经网络': 'Neural Networks',
  '大模型': 'Large Language Models',
  '提示词工程': 'Prompt Engineering',
  '智能体开发': 'Agent Development',
  '模型微调': 'Model Fine-tuning',
  '模型部署': 'Model Deployment',
  'PyTorch': 'PyTorch',
  'TensorFlow': 'TensorFlow',
  'OpenCV': 'OpenCV',
  'Scikit-learn': 'Scikit-learn',
  '数据挖掘': 'Data Mining',

  'Java': 'Java',
  'Spring Boot': 'Spring Boot',
  'Spring Cloud': 'Spring Cloud',
  'MyBatis': 'MyBatis',
  'MySQL': 'MySQL',
  'Redis': 'Redis',
  'Docker': 'Docker',
  'Kubernetes': 'Kubernetes',
  '微服务': 'Microservices',
  '系统架构': 'System Architecture',
  '全栈开发': 'Full-Stack Development',
  '前端工程化': 'Frontend Engineering',
  'Vue3': 'Vue 3',
  'React': 'React',
  'TypeScript': 'TypeScript',
  'Node.js': 'Node.js',
  'Go': 'Go',
  'Python': 'Python',
  '软件测试': 'Software Testing',
  '敏捷开发': 'Agile Development',
  'CI/CD': 'CI/CD',
  'Git': 'Git',
  'API设计': 'API Design',

  '统计学': 'Statistics',
  '数据可视化': 'Data Visualization',
  '数据清洗': 'Data Cleaning',
  '数据仓库': 'Data Warehouse',
  'ETL': 'ETL',
  '商业分析': 'Business Analysis',
  'A/B测试': 'A/B Testing',
  'Pandas': 'Pandas',
  'NumPy': 'NumPy',
  'Tableau': 'Tableau',
  'PowerBI': 'PowerBI',
  'ECharts': 'ECharts',
  'SQL分析': 'SQL Analytics',
  'R语言': 'R',
  '时间序列分析': 'Time Series Analysis',

  'Web安全': 'Web Security',
  '渗透测试': 'Penetration Testing',
  '逆向工程': 'Reverse Engineering',
  '加密算法': 'Cryptography',
  '密码协议': 'Cryptographic Protocols',
  '安全审计': 'Security Auditing',
  '攻防演练': 'Attack and Defense Drill',
  'CTF': 'CTF',
  '漏洞分析': 'Vulnerability Analysis',
  '取证分析': 'Digital Forensics',
  '区块链安全': 'Blockchain Security',
  '智能合约': 'Smart Contracts',
  '零信任架构': 'Zero Trust Architecture',
  '安全运维': 'Security Operations',

  '单片机': 'Microcontroller',
  'STM32': 'STM32',
  '51单片机': '8051 MCU',
  'FPGA': 'FPGA',
  'Verilog': 'Verilog',
  '嵌入式C': 'Embedded C',
  '嵌入式Linux': 'Embedded Linux',
  '电路设计': 'Circuit Design',
  'PCB设计': 'PCB Design',
  'Altium Designer': 'Altium Designer',
  '硬件调试': 'Hardware Debugging',
  '电机驱动': 'Motor Drive',
  'RTOS': 'RTOS',
  'Arduino': 'Arduino',
  '树莓派': 'Raspberry Pi',
  '物联网': 'Internet of Things',
  '传感器': 'Sensors',
  'MQTT': 'MQTT',
  '边缘计算': 'Edge Computing',
  '无线通信': 'Wireless Communication',
  'LoRa': 'LoRa',
  'ZigBee': 'ZigBee',
  '嵌入式网关': 'Embedded Gateway',
  '数据采集': 'Data Acquisition',
  '智能终端': 'Smart Terminal',
  '设备联调': 'Device Integration',
  '云端接入': 'Cloud Connectivity',
  '数字孪生': 'Digital Twin',
  '机器人控制': 'Robot Control',
  'ROS': 'ROS',
  '运动规划': 'Motion Planning',
  '机器视觉': 'Machine Vision',
  '控制算法': 'Control Algorithms',
  'PLC': 'PLC',
  '自动化产线': 'Automated Production Line',
  '路径规划': 'Path Planning',
  'SLAM': 'SLAM',
  '伺服控制': 'Servo Control',
  '机械臂': 'Robotic Arm',
  '人机协作': 'Human-Robot Collaboration',

  '算法设计': 'Algorithm Design',
  '数据结构': 'Data Structures',
  '数学建模': 'Mathematical Modeling',
  'MATLAB': 'MATLAB',
  'Lingo': 'Lingo',
  'SPSS': 'SPSS',
  '线性规划': 'Linear Programming',
  '组合优化': 'Combinatorial Optimization',
  '概率统计': 'Probability and Statistics',
  '数值分析': 'Numerical Analysis',
  '微分方程': 'Differential Equations',
  '图论': 'Graph Theory',
  '启发式算法': 'Heuristic Algorithms',
  '蒙特卡洛模拟': 'Monte Carlo Simulation',
  '运筹学': 'Operations Research',
  '动态规划': 'Dynamic Programming',

  'Android': 'Android',
  'HarmonyOS': 'HarmonyOS',
  'Flutter': 'Flutter',
  'Uni-app': 'Uni-app',
  '小程序开发': 'Mini Program Development',
  '交互设计': 'Interaction Design',
  'UI设计': 'UI Design',
  'UX设计': 'UX Design',
  '原型设计': 'Prototyping',
  '用户研究': 'User Research',
  '前端动画': 'Frontend Motion Design',
  '多端适配': 'Multi-device Adaptation',
  'Figma': 'Figma',
  '平面设计': 'Graphic Design',
  '视觉传达': 'Visual Communication',
  '创意设计': 'Creative Design',
  'Photoshop': 'Photoshop',
  'Illustrator': 'Illustrator',
  '视频剪辑': 'Video Editing',
  '三维建模': '3D Modeling',
  'Blender': 'Blender',
  'Maya': 'Maya',
  '3ds Max': '3ds Max',
  'After Effects': 'After Effects',
  '渲染': 'Rendering',
  '多媒体制作': 'Multimedia Production',
  '品牌设计': 'Brand Design',
  '动效设计': 'Motion Design',

  '产品策划': 'Product Planning',
  '需求分析': 'Requirements Analysis',
  '用户故事': 'User Stories',
  '项目管理': 'Project Management',
  '敏捷协作': 'Agile Collaboration',
  'OKR': 'OKR',
  '风险评估': 'Risk Assessment',
  '资源统筹': 'Resource Coordination',
  '团队协作': 'Team Collaboration',
  '路演汇报': 'Pitch Presentation',
  '文档写作': 'Documentation',
  '流程设计': 'Process Design',
  '商业计划书': 'Business Plan',
  '市场调研': 'Market Research',
  '财务分析': 'Financial Analysis',
  '竞品分析': 'Competitor Analysis',
  '营销策略': 'Marketing Strategy',
  '路演技巧': 'Pitching Skills',
  '投融资': 'Investment and Financing',
  '盈利模式': 'Revenue Model',
  '商业模式设计': 'Business Model Design',
  '运营策略': 'Operations Strategy',
  '商业运营': 'Business Operations',
  '品牌运营': 'Brand Operations'
}

export const formatTag = (tag: string, locale: string): string => {
  if (locale === 'en') {
    return tagTranslations[tag] || tag
  }

  const entry = Object.entries(tagTranslations).find(([, value]) => value === tag)
  return entry ? entry[0] : tag
}

const normalizeTag = (tag: string): string => tag.trim().replace(STAR_SUFFIX_REGEX, '').toLowerCase()

const buildMetricIndex = (metrics?: Record<string, number>) => {
  const normalized: Record<string, number> = {}
  if (!metrics) {
    return normalized
  }
  Object.entries(metrics).forEach(([key, value]) => {
    const normalizedKey = normalizeTag(key)
    normalized[normalizedKey] = (normalized[normalizedKey] || 0) + (Number(value) || 0)
  })
  return normalized
}

const getMetricValue = (metrics: Record<string, number>, tag: string): number => {
  const key = normalizeTag(tag)
  return metrics[key] || 0
}

const calculateTagContribution = (
  tag: string,
  levelIndex: Record<string, number>,
  xpIndex: Record<string, number>,
  endorsementIndex: Record<string, number>
): number => {
  const level = getMetricValue(levelIndex, tag)
  const xp = getMetricValue(xpIndex, tag)
  const endorsement = getMetricValue(endorsementIndex, tag)
  if (level <= 0 && xp <= 0 && endorsement <= 0) {
    return 0
  }
  return (level * 20) + (xp / 15) + (endorsement * 5)
}

export const buildRadarCategoryScores = (
  categories: RadarCategory[],
  skillLevels?: Record<string, number>,
  skillXP?: Record<string, number>,
  endorsements?: Record<string, number>
) => {
  const levelIndex = buildMetricIndex(skillLevels)
  const xpIndex = buildMetricIndex(skillXP)
  const endorsementIndex = buildMetricIndex(endorsements)

  const rawScores = categories.map((category) => {
    const skillScore = category.tags.reduce((sum, tag) => {
      return sum + calculateTagContribution(tag, levelIndex, xpIndex, endorsementIndex)
    }, 0)

    const domainScore = [category.domain, ...category.legacyDomains].reduce((maxScore, tag) => {
      const score = calculateTagContribution(tag, levelIndex, xpIndex, endorsementIndex)
      return Math.max(maxScore, score)
    }, 0)

    return skillScore + domainScore
  })

  const maxRaw = Math.max(...rawScores, 1)

  return categories.map((category, index) => ({
    name: category.name,
    raw: rawScores[index],
    value: Math.round((rawScores[index] / maxRaw) * 100)
  }))
}

export const buildRadarCategoriesFromMappings = (
  domainMappings: DomainWithCapabilities[],
  options?: {
    selectedTags?: string[]
    skillLevels?: Record<string, number>
    skillXP?: Record<string, number>
    endorsements?: Record<string, number>
    limit?: number
  }
): RadarCategory[] => {
  const limit = Math.max(3, Math.min(options?.limit || 6, 8))
  if (!domainMappings.length) return []

  const selectedIndex = new Set((options?.selectedTags || []).map(normalizeTag))
  const levelIndex = buildMetricIndex(options?.skillLevels)
  const xpIndex = buildMetricIndex(options?.skillXP)
  const endorsementIndex = buildMetricIndex(options?.endorsements)

  const ranked = domainMappings
    .map((mapping) => {
      const tags = Array.from(new Set((mapping.capabilities || []).map(item => item.name).filter(Boolean)))
      const normalizedTags = tags.map(normalizeTag)
      const selectedCount = normalizedTags.filter(tag => selectedIndex.has(tag)).length
      const metricScore = tags.reduce((sum, tag) => {
        return sum + calculateTagContribution(tag, levelIndex, xpIndex, endorsementIndex)
      }, 0)
      const priority = metricScore + (selectedCount * 25)

        return {
          category: {
          name: mapping.domain.name,
          domain: mapping.domain.name,
          legacyDomains: [mapping.domain.code].filter(Boolean),
          tags
        },
        priority,
        selectedCount,
        capabilityCount: tags.length
      }
    })
    .filter(item => item.category.tags.length > 0)
    .sort((left, right) => {
      if (right.priority !== left.priority) return right.priority - left.priority
      if (right.selectedCount !== left.selectedCount) return right.selectedCount - left.selectedCount
      if (right.capabilityCount !== left.capabilityCount) return right.capabilityCount - left.capabilityCount
      return left.category.name.localeCompare(right.category.name, 'zh-CN')
    })

  const related = ranked.filter(item => item.priority > 0).slice(0, limit)
  if (related.length >= Math.min(4, limit)) {
    return related.map(item => item.category)
  }

  const fallback = new Map<string, RadarCategory>()
  related.forEach(item => fallback.set(item.category.name, item.category))
  ranked.forEach(item => {
    if (fallback.size >= limit) return
    fallback.set(item.category.name, item.category)
  })

  return Array.from(fallback.values()).slice(0, limit)
}

export const getPredefinedTags = (t: any) =>
  predefinedTagGroups.map((group) => ({
    name: t(`tags.categories.${group.key}`),
    domain: group.domain,
    legacyDomains: [...group.legacyDomains],
    tags: [...group.tags]
  }))
