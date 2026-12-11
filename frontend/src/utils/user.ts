export function getAvatarUrl(url: string | null | undefined): string {
    if (!url) return '';
    
    // 如果是外部链接 (如 DiceBear 或 ui-avatars.com)，直接返回
    if (url.startsWith('http')) {
        return url;
    }
    
    // 如果是系统内部文件路径但没有 /api 前缀，补全它
    if (url.startsWith('/files/view/')) {
        return `/api${url}`;
    }
    
    // 已经是 /api 开头或已经是其他有效路径
    return url;
}

export interface UserLike {
    name?: string | null;
    nickname?: string | null;
    realName?: string | null;
    uid?: string | null;
    email?: string | null;
    roles?: string[] | null;
    [key: string]: any;
}

function pickFirstText(...values: Array<string | null | undefined>): string {
    for (const value of values) {
        if (typeof value === 'string' && value.trim()) {
            return value.trim();
        }
    }
    return '';
}

export function getUserDisplayName(user: UserLike | null | undefined): string {
    const uid = pickFirstText(user?.uid);
    const roles = Array.isArray(user?.roles) ? user.roles : [];
    const explicitName = pickFirstText(user?.name);
    const realName = pickFirstText(user?.realName);
    const nickname = pickFirstText(user?.nickname);
    const isAdmin = roles.includes('ROLE_ADMIN') || roles.includes('ROLE_DEPT_ADMIN');
    const isSystemUser = uid === '9999999999' || uid === 'SYS_AST_99';

    if (explicitName) return explicitName;
    if (!isAdmin && !isSystemUser && realName) return realName;
    return pickFirstText(nickname, realName, uid);
}

export function getUserDisplayUid(user: UserLike | null | undefined, maxLength = 10): string {
    const emailPrefix = pickFirstText(user?.email).split('@')[0]?.replace(/[^A-Za-z0-9_]/g, '') || '';
    if (emailPrefix) {
        return emailPrefix.slice(0, maxLength);
    }
    return pickFirstText(user?.uid);
}

export function normalizeUserIdentity<T extends UserLike>(user: T | null | undefined): T | null | undefined {
    if (!user) return user;
    const name = getUserDisplayName(user);
    return {
        ...user,
        name,
        nickname: name || user.nickname,
        displayUid: getUserDisplayUid(user),
    };
}


/**
 * Get avatar background color class based on type and user roles
 * @param type User or Group
 * @param roles List of roles (only for USER type)
 * @returns Tailwind CSS background color class
 */
export function getAvatarColorClass(type: 'USER' | 'GROUP', roles?: string[] | null | undefined): string {
    if (type === 'GROUP') {
        // Group always uses amber color
        return '!bg-[#f59e0b] !text-white';
    }
    return getRoleColorClass(roles);
}

/**
 * Get avatar background color class based on user roles
 * @param roles List of roles
 * @returns Tailwind CSS background color class
 */
export function getRoleColorClass(roles: string[] | null | undefined): string {
    const defaultClass = '!bg-primary-100 !text-primary-600';
    if (!roles || roles.length === 0) return defaultClass;
    
    // Priority: Admin > Teacher > Student
    // Use dark background with white text
    if (roles.includes('ROLE_ADMIN') || roles.includes('ROLE_DEPT_ADMIN')) return '!bg-purple-600 !text-white';
    // Teacher: Indigo
    if (roles.includes('ROLE_TEACHER')) return '!bg-indigo-600 !text-white';
    // Student: Sky blue
    if (roles.includes('ROLE_STUDENT')) return '!bg-sky-500 !text-white';
    
    return defaultClass;
}
