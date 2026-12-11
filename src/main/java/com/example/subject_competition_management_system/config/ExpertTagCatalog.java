package com.example.subject_competition_management_system.config;

import java.util.List;

public final class ExpertTagCatalog {

    public static final String DOMAIN_GROUP = "领域";
    public static final String SKILL_GROUP = "技能";

    private static final List<ExpertDomainDefinition> DOMAIN_DEFINITIONS = List.of(
            ExpertDomainDefinition.of(
                    "人工智能与大模型应用",
                    "覆盖机器学习、生成式 AI、智能体开发与行业智能化落地的竞赛方向。",
                    "人工智能基础", "机器学习", "深度学习", "计算机视觉", "自然语言处理", "强化学习", "神经网络",
                    "大模型", "提示词工程", "智能体开发", "模型微调", "模型部署", "PyTorch", "TensorFlow",
                    "OpenCV", "Scikit-learn", "数据挖掘"),
            ExpertDomainDefinition.of(
                    "软件工程与全栈开发",
                    "覆盖后端架构、前端工程、测试运维与工程协同的综合开发竞赛方向。",
                    "Java", "Spring Boot", "Spring Cloud", "MyBatis", "MySQL", "Redis", "Docker",
                    "Kubernetes", "微服务", "系统架构", "全栈开发", "前端工程化", "Vue3", "React",
                    "TypeScript", "Node.js", "Go", "Python", "软件测试", "敏捷开发", "CI/CD", "Git", "API设计"),
            ExpertDomainDefinition.of(
                    "数据科学与商业智能",
                    "覆盖数据治理、统计分析、数据产品与商业洞察的竞赛方向。",
                    "数据分析", "统计学", "数据可视化", "数据清洗", "数据仓库", "ETL", "商业分析", "A/B测试",
                    "Pandas", "NumPy", "Tableau", "PowerBI", "ECharts", "SQL分析", "R语言", "时间序列分析"),
            ExpertDomainDefinition.of(
                    "网络安全与密码技术",
                    "覆盖攻防演练、漏洞分析、密码协议与安全运营的竞赛方向。",
                    "Web安全", "渗透测试", "逆向工程", "加密算法", "密码协议", "安全审计", "攻防演练", "CTF",
                    "漏洞分析", "取证分析", "区块链安全", "智能合约", "零信任架构", "安全运维"),
            ExpertDomainDefinition.of(
                    "电子设计与嵌入式系统",
                    "覆盖电路设计、嵌入式开发、硬件调试与系统联调的竞赛方向。",
                    "单片机", "STM32", "51单片机", "FPGA", "Verilog", "嵌入式C", "嵌入式Linux",
                    "电路设计", "PCB设计", "Altium Designer", "硬件调试", "电机驱动", "RTOS", "Arduino",
                    "树莓派"),
            ExpertDomainDefinition.of(
                    "物联网与智能感知",
                    "覆盖感知采集、设备互联、边缘计算与智能终端的竞赛方向。",
                    "物联网", "传感器", "MQTT", "边缘计算", "无线通信", "LoRa", "ZigBee", "嵌入式网关",
                    "数据采集", "智能终端", "设备联调", "云端接入", "数字孪生"),
            ExpertDomainDefinition.of(
                    "机器人与自动化控制",
                    "覆盖机器人系统、自动控制、视觉导航与智能制造的竞赛方向。",
                    "机器人控制", "ROS", "运动规划", "机器视觉", "控制算法", "PLC", "自动化产线",
                    "路径规划", "SLAM", "伺服控制", "机械臂", "人机协作"),
            ExpertDomainDefinition.of(
                    "算法设计与数学建模",
                    "覆盖算法竞赛、建模求解、科学计算与优化决策的竞赛方向。",
                    "算法设计", "数据结构", "数学建模", "MATLAB", "Lingo", "SPSS", "线性规划",
                    "组合优化", "概率统计", "数值分析", "微分方程", "图论", "启发式算法", "蒙特卡洛模拟",
                    "运筹学", "动态规划"),
            ExpertDomainDefinition.of(
                    "移动应用与交互体验",
                    "覆盖移动端开发、交互设计、多端适配与产品体验优化的竞赛方向。",
                    "Android", "HarmonyOS", "Flutter", "Uni-app", "小程序开发", "交互设计", "UI设计",
                    "UX设计", "原型设计", "用户研究", "前端动画", "多端适配", "Figma"),
            ExpertDomainDefinition.of(
                    "数字媒体与视觉设计",
                    "覆盖视觉表达、数字内容生产、三维设计与创意传播的竞赛方向。",
                    "平面设计", "视觉传达", "创意设计", "Photoshop", "Illustrator", "视频剪辑",
                    "三维建模", "Blender", "Maya", "3ds Max", "After Effects", "渲染", "多媒体制作",
                    "品牌设计", "动效设计"),
            ExpertDomainDefinition.of(
                    "产品策划与项目管理",
                    "覆盖需求分析、产品规划、项目推进与团队协同的竞赛方向。",
                    "产品策划", "需求分析", "用户故事", "项目管理", "敏捷协作", "OKR", "风险评估",
                    "资源统筹", "团队协作", "路演汇报", "文档写作", "流程设计"),
            ExpertDomainDefinition.of(
                    "创新创业与商业运营",
                    "覆盖创业计划、商业模式、市场运营与投融资表达的竞赛方向。",
                    "商业计划书", "市场调研", "财务分析", "竞品分析", "营销策略", "路演技巧",
                    "投融资", "盈利模式", "商业模式设计", "运营策略", "商业运营", "品牌运营")
    );

    private ExpertTagCatalog() {
    }

    public static List<ExpertDomainDefinition> domainDefinitions() {
        return DOMAIN_DEFINITIONS;
    }

    public static final class ExpertDomainDefinition {
        private final String name;
        private final String description;
        private final List<String> relatedSkills;

        private ExpertDomainDefinition(String name, String description, List<String> relatedSkills) {
            this.name = name;
            this.description = description;
            this.relatedSkills = List.copyOf(relatedSkills);
        }

        public static ExpertDomainDefinition of(String name, String description, String... relatedSkills) {
            return new ExpertDomainDefinition(name, description, List.of(relatedSkills));
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public List<String> getRelatedSkills() {
            return relatedSkills;
        }
    }
}
