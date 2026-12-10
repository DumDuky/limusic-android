<script lang="ts">
	import { page } from '$app/state';
	import { HugeiconsIcon } from '@hugeicons/svelte';
	import {
		Home01Icon,
		Search01Icon,
		LibraryIcon,
		Settings01Icon,
		Chart02Icon,
		PodcastIcon
	} from '@hugeicons/core-free-icons';
	import AccountMenu from './AccountMenu.svelte';
	import { ui } from '$lib/player.svelte';
	import { t } from '$lib/i18n.svelte';

	const nav = [
		{ href: '/', label: t('nav.home'), icon: Home01Icon },
		{ href: '/search', label: t('nav.search'), icon: Search01Icon },
		{ href: '/library', label: t('nav.library'), icon: LibraryIcon },
		{ href: '/podcasts', label: t('nav.podcasts'), icon: PodcastIcon },
		{ href: '/stats', label: t('nav.stats'), icon: Chart02Icon }
	];

	const isActive = (href: string) =>
		href === '/' ? page.url.pathname === '/' : page.url.pathname.startsWith(href);
</script>

<!-- The phone's replacement for the sidebar: four routes plus the account control the titlebar
     owns on desktop, and Settings. Part of the flex column, not fixed: the WebView's safe-area
     inset is honoured by padding, and the player bar above it is never covered. -->
<nav
	class="mobile-nav flex shrink-0 items-stretch border-t bg-sidebar text-sidebar-foreground"
	aria-label="Primary"
>
	{#each nav as n (n.href)}
		<a
			href={n.href}
			class="flex min-w-0 flex-1 flex-col items-center justify-center gap-0.5 px-1 pb-1 pt-1.5 text-[10px] font-medium transition-colors {isActive(
				n.href
			)
				? 'text-primary'
				: 'text-sidebar-foreground/60 active:bg-sidebar-accent/60'}"
		>
			<HugeiconsIcon icon={n.icon} class="h-[22px] w-[22px]" strokeWidth={1.8} />
			<span class="w-full truncate text-center">{n.label}</span>
		</a>
	{/each}

	<!-- AccountMenu draws its own trigger (avatar + name) and a fixed popover anchored to it. In the
	     nav only the avatar is visible; no label, because its 44px trigger plus a label made the
	     nav row taller than the other cells and pushed "Account" below the bar. -->
	<div class="flex h-[52px] min-w-0 flex-1 items-center justify-center">
		<AccountMenu />
	</div>

	<button
		type="button"
		onclick={() => (ui.settingsOpen = true)}
		class="flex min-w-0 flex-1 flex-col items-center justify-center gap-0.5 px-1 pb-1 pt-1.5 text-[10px] font-medium text-sidebar-foreground/60 transition-colors active:bg-sidebar-accent/60"
	>
		<HugeiconsIcon icon={Settings01Icon} class="h-[22px] w-[22px]" strokeWidth={1.8} />
		<span class="w-full truncate text-center">{t('nav.settings')}</span>
	</button>
</nav>
