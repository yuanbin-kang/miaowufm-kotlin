package com.miaowufm.player.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.miaowufm.player.ui.common.AppCompactPageHeader
import com.miaowufm.player.ui.common.AppNoticeCard
import com.miaowufm.player.ui.common.MiaoWuScreenBackground

enum class LegalDocumentKind(val title: String) {
    UserAgreement("用户协议"),
    PrivacyPolicy("隐私政策"),
    MembershipServiceAgreement("会员服务协议")
}

private data class LegalSection(val title: String, val body: String)

private val agreementSections = listOf(
    LegalSection("一、协议范围", "本协议是你与喵呜FM服务提供方之间关于注册、登录及使用喵呜FM客户端、网站和相关服务的约定。使用服务前请完整阅读并理解本协议；勾选同意、注册、登录或继续使用服务，视为你接受本协议。"),
    LegalSection("二、账号与安全", "你应使用真实、合法且可正常接收验证信息的账号资料，并妥善保管账号、密码和设备。不得出租、出借、出售账号，不得冒用他人身份。发现异常登录或账号被盗时，应及时修改密码并通过“联系我们”反馈。因主动泄露或保管不当产生的损失，由账号使用者承担相应责任。"),
    LegalSection("三、服务内容", "喵呜FM提供广播剧、漫画、小说的浏览、播放与阅读，收藏、历史、下载、消息、社区互动及会员增值服务。部分内容可能由第三方或网络来源提供，实际可用范围、更新频率和清晰度以页面展示为准。我们会持续改进服务，但不承诺任何内容永久存在或始终可访问。"),
    LegalSection("四、社区规范", "使用社区发帖、回复、上传图片或分享内容时，不得发布违法违规、侵害他人权益、恶意骚扰、虚假诈骗、泄露隐私或破坏平台正常运行的内容。你应确保对上传内容拥有合法权利。平台可依据法律要求及社区规则对内容采取提示、限制展示、下架或删除等措施，并保留必要的处理记录。"),
    LegalSection("五、知识产权", "客户端程序、界面设计、文字、标识及平台自行制作的内容，其合法权益归相应权利人所有。未经许可，不得反向用于商业分发、批量抓取、绕过访问控制或传播受保护资源。第三方作品的权利归原权利人所有；如认为内容侵权，可通过“设置—联系我们”提交作品信息和权利证明。"),
    LegalSection("六、会员与付费", "会员、喵币或其他增值服务的价格、期限、权益及适用范围以购买页面为准。虚拟权益一经实际消耗通常无法恢复；法律另有规定的除外。遇到重复扣费、到账异常等问题，可提供订单信息联系客服核查。"),
    LegalSection("七、服务变更与中断", "因维护升级、网络故障、第三方服务变化、不可抗力或法律政策要求，服务可能暂停、调整或终止。我们会在可行范围内通过公告或消息提示。离线缓存仍可能受到授权期限、文件完整性和设备存储状态影响。"),
    LegalSection("八、责任边界", "你应自行判断网络内容的真实性与适用性。对于非平台可控的网络、设备、第三方服务或用户行为造成的损失，我们将在法律允许范围内承担相应责任。任何条款均不排除法律规定不得排除或限制的责任。"),
    LegalSection("九、未成年人保护", "未成年人应在监护人指导和同意下使用服务。监护人应关注使用时长、付费行为和社区互动。发现涉及未成年人的不适当内容或权益问题，可通过联系我们渠道反馈。"),
    LegalSection("十、协议更新与联系", "为适应功能、法律或运营变化，本协议可能更新。重要变化会通过客户端公告或页面提示。对本协议或账号处理有疑问，可在“设置—联系我们”中使用官方渠道联系。")
)

private val membershipServiceSections = listOf(
    LegalSection("一、协议范围", "本协议适用于喵呜FM提供的会员增值服务。你在会员中心勾选同意并主动购买会员套餐，即表示已阅读、理解并同意本协议。用户协议、隐私政策以及购买页面明确展示的套餐信息，与本协议共同构成会员服务的使用规则。"),
    LegalSection("二、会员服务内容", "会员可在有效期内使用购买页面展示的专属权益，包括但不限于会员身份标识、部分内容或功能的会员权限、下载或字幕相关权益及服务端实际配置的其他权益。具体权益、适用内容和使用次数以会员中心实时展示及服务端实际返回为准。"),
    LegalSection("三、套餐、价格与有效期", "可购买的套餐名称、价格、有效天数和具体权益以提交订单前页面展示为准。支付金额以实际生成的订单为准。会员有效期自支付成功并完成权益发放后起算；不同套餐的有效期可以按系统规则叠加或更新。"),
    LegalSection("四、无自动续费", "当前会员服务不提供自动续费，也不会因一次购买而获得后续自动扣款授权。会员到期后，如需继续使用会员权益，需要你再次进入会员中心主动选择套餐并完成支付。"),
    LegalSection("五、支付与权益到账", "你应通过会员中心当前提供的支付方式完成付款，并以订单页面显示的金额为准。支付成功后系统会将相应会员权益同步到当前登录账号。遇到支付成功但权益未到账、重复扣费或订单状态异常时，可通过客户端官方联系渠道提交订单信息进行核查。"),
    LegalSection("六、会员权益使用", "会员权益仅供购买账号本人在正常使用喵呜FM服务时使用。不得通过出租、出借、出售账号，批量共享权益，恶意绕过次数或权限限制，自动化滥用接口等方式损害平台或其他用户的正常使用。因违规使用造成的异常权益可以依法依约采取限制、暂停或终止措施。"),
    LegalSection("七、内容与第三方服务", "部分会员权益可能依赖网络内容、支付渠道、存储服务或其他第三方能力。受版权授权、上游接口、网络环境、设备能力或第三方服务调整影响，具体内容或功能可能发生变化。我们会在可行范围内提供替代方案或页面提示，但不承诺任一第三方内容永久可用。"),
    LegalSection("八、退款与订单处理", "会员属于数字化增值服务。退款、撤销或异常订单处理按照适用法律规定、支付渠道规则以及订单实际状态执行。对于尚未生效、重复扣费、错误扣款或依法应当处理的情形，可联系客服核查；任何条款均不限制法律赋予消费者的权利。"),
    LegalSection("九、账号与会员安全", "会员权益绑定至实际购买时使用的账号。请妥善保管账号、密码和设备，不要将账号提供给他人共同使用。因账号泄露、主动共享或非平台原因导致的权益损失，应及时修改密码并联系官方渠道处理。"),
    LegalSection("十、服务调整与终止", "因产品升级、运营调整、法律政策要求、不可抗力或第三方服务重大变化，会员权益的名称、实现方式或适用范围可能调整。涉及用户重要权益的变更会通过会员中心、公告或消息等合理方式提示；已购买权益的处理将遵守适用法律和已生效订单约定。"),
    LegalSection("十一、未成年人购买", "未成年人应在监护人指导和同意下使用付费会员服务。监护人应关注会员购买、支付金额和账号使用情况。如对未成年人支付行为存在异议，可通过官方联系渠道提交必要信息申请核查，并依适用法律处理。"),
    LegalSection("十二、协议更新与联系", "为适应功能、会员权益或法律要求变化，本协议可能更新。重要修改会通过客户端页面或公告进行提示。对会员套餐、订单、权益到账或本协议内容有疑问，可通过“设置—联系我们”中的官方渠道联系。")
)
private val privacySections = listOf(
    LegalSection("一、我们处理的信息", "为提供账号与同步服务，我们处理账号、昵称、头像、邮箱及会员状态；为提供播放、阅读和下载服务，我们处理收藏、历史、进度、下载任务和必要的内容标识；为提供社区功能，我们处理帖子、回复、点赞、关注及你主动上传的图片；为保障安全和排查故障，我们可能处理设备标识、系统版本、应用版本、网络状态、登录记录和崩溃日志。"),
    LegalSection("二、权限使用", "相册或照片权限仅在你主动选择头像、社区图片或保存图片时使用；通知权限用于播放控制、下载进度及你选择接收的消息；网络权限用于获取内容和同步数据；存储相关能力用于你主动发起的下载和离线阅读。拒绝非必要权限不会影响其他无关功能，你可以在系统设置中随时关闭。"),
    LegalSection("三、使用目的", "我们仅为实现你主动使用的功能、保持登录与跨设备同步、处理订单和会员权益、保障账号与服务安全、修复故障及履行法定义务而使用信息。不会将个人信息出售给第三方，也不会将信息用于与上述目的无关的自动化决策。"),
    LegalSection("四、本地存储与缓存", "播放缓存、图片缓存、下载内容和部分阅读进度会保存在你的设备上。你可以在设置中清空缓存，或在下载管理中删除离线内容。卸载应用可能删除未同步的本地数据，请在操作前确认重要进度已经同步。"),
    LegalSection("五、共享与第三方服务", "只有在完成内容加载、支付、图片托管、消息通知、登录授权或法律要求所必需时，才会向相应服务提供方传递最少必要信息。第三方页面和服务受其自身隐私规则约束；跳转前请留意页面来源。未经你的单独同意或法律要求，我们不会公开披露可识别你的个人信息。"),
    LegalSection("六、保存期限", "账号资料在账号存续期间保存；收藏、历史和社区内容保存至你删除、注销账号或达到业务与法定保存期限；安全日志仅在排查风险和履行法定义务所需期限内保存。超过期限后会删除或匿名化处理，法律另有要求的除外。"),
    LegalSection("七、你的权利", "你可以在个人资料和设置中查看或修改账号资料，管理收藏、历史、下载和社区内容；可以申请注销账号。注销后，我们会按法律和业务规则删除或匿名化个人信息。对无法在客户端完成的访问、更正、删除或撤回同意请求，可通过“设置—联系我们”提出。"),
    LegalSection("八、安全措施", "我们通过传输加密、访问控制、最小权限、异常登录检查和备份等措施保护信息。互联网环境无法保证绝对安全；如发生可能影响你权益的安全事件，我们会按法律要求采取补救并进行通知。"),
    LegalSection("九、未成年人信息", "未成年人应在监护人指导下使用服务。我们不会主动以营销为目的收集未成年人信息。监护人认为未成年人信息被不当处理时，可通过联系我们渠道要求核查和处理。"),
    LegalSection("十、政策更新与联系", "功能或法律要求发生变化时，本政策可能更新。重大变化会以公告或显著提示说明。有关个人信息处理、账号注销或安全事件的问题，请通过客户端“设置—联系我们”提供的信息联系。")
)

@Composable
fun LegalDocumentPage(
    kind: LegalDocumentKind,
    onBack: () -> Unit,
    bottomContentPadding: Dp = 132.dp
) {
    val sections = when (kind) {
        LegalDocumentKind.UserAgreement -> agreementSections
        LegalDocumentKind.PrivacyPolicy -> privacySections
        LegalDocumentKind.MembershipServiceAgreement -> membershipServiceSections
    }
    val dateText = if (kind == LegalDocumentKind.MembershipServiceAgreement) {
        "更新日期：2026年9月13日\n生效日期：2026年9月13日"
    } else {
        "更新日期：2026年7月31日\n生效日期：2026年7月31日"
    }
    BackHandler(onBack = onBack)
    MiaoWuScreenBackground {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            topBar = {
                AppCompactPageHeader(
                    title = kind.title,
                    onBack = onBack,
                    modifier = Modifier.statusBarsPadding()
                )
            }
        ) { padding ->
            SelectionContainer {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 12.dp,
                        bottom = bottomContentPadding + 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        AppNoticeCard(
                            title = "喵呜FM ${kind.title}",
                            message = dateText
                        )
                    }
                    sections.forEach { section ->
                        item(key = section.title) {
                            androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    section.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * 1.15f
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
