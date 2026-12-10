<script lang="ts">
	import { goto } from '$app/navigation';
	import * as api from '$lib/api';
	import type { BrowseItem } from '$lib/api';
	import { t } from '$lib/i18n.svelte';
	import { PodcastIcon } from '@hugeicons/core-free-icons';
	import { HugeiconsIcon } from '@hugeicons/svelte';

	let query = $state('');
	let shows = $state<BrowseItem[] | null>(null);
	let loading = $state(false);
	let failed = $state(false);

	// One-tap starting points for someone who does not know what to search for.
	const IDEAS = ['News', 'Comedy', 'True crime', 'Science', 'History', 'Storytelling'];

	async function run() {
		const q = query.trim();
		if (!q || loading) return;
		loading = true;
		failed = false;
		try {
			const results = await api.searchAll(q);
			// A podcast show comes back as a playlist row; its episodes play from its page, and
			// keep playing with the screen off through the background media service.
			shows = results.playlists;
		} catch {
			failed = true;
			shows = null;
		} finally {
			loading = false;
		}
	}

	function pick(idea: string) {
		query = idea;
		void run();
	}
</script>

<main class="mx-auto flex w-full max-w-xl flex-col gap-4 px-4 pb-24 pt-4">
	<header>
		<h1 class="flex items-center gap-2 text-xl font-semibold">
			<HugeiconsIcon icon={PodcastIcon} class="h-6 w-6 text-primary" />
			{t('podcasts.title')}
		</h1>
		<p class="mt-1 text-sm text-muted-foreground">{t('podcasts.hint')}</p>
	</header>

	<form
		class="flex gap-2"
		onsubmit={(e) => {
			e.preventDefault();
			void run();
		}}
	>
		<input
			type="search"
			bind:value={query}
			placeholder={t('podcasts.placeholder')}
			class="min-w-0 flex-1 rounded-full bg-muted px-4 py-3 text-base outline-none placeholder:text-muted-foreground focus:ring-2 focus:ring-primary"
		/>
		<button
			type="submit"
			disabled={loading || !query.trim()}
			class="shrink-0 rounded-full bg-primary px-5 py-3 font-medium text-primary-foreground transition-opacity disabled:opacity-40"
		>
			{t('podcasts.search')}
		</button>
	</form>

	{#if shows === null && !loading}
		<div class="flex flex-wrap gap-2">
			{#each IDEAS as idea}
				<button
					type="button"
					onclick={() => pick(idea)}
					class="rounded-full bg-muted px-4 py-2 text-sm transition-colors active:bg-primary/20"
				>
					{idea}
				</button>
			{/each}
		</div>
	{/if}

	{#if loading}
		<p class="py-8 text-center text-sm text-muted-foreground">{t('podcasts.loading')}</p>
	{:else if failed}
		<p class="py-8 text-center text-sm text-destructive">{t('podcasts.failed')}</p>
	{:else if shows !== null && shows.length === 0}
		<p class="py-8 text-center text-sm text-muted-foreground">{t('podcasts.empty')}</p>
	{:else if shows}
		<ul class="flex flex-col gap-1">
			{#each shows as show (show.id)}
				<li>
					<button
						type="button"
						onclick={() => goto(`/playlist/${show.id}`)}
						class="flex w-full items-center gap-3 rounded-xl px-2 py-3 text-left transition-colors active:bg-muted"
					>
						{#if show.thumbnail}
							<img src={show.thumbnail} alt="" class="size-14 shrink-0 rounded-lg object-cover" loading="lazy" />
						{:else}
							<span class="flex size-14 shrink-0 items-center justify-center rounded-lg bg-muted">
								<HugeiconsIcon icon={PodcastIcon} class="h-6 w-6 text-muted-foreground" />
							</span>
						{/if}
						<span class="min-w-0">
							<span class="block truncate font-medium">{show.title}</span>
							{#if show.subtitle}
								<span class="block truncate text-sm text-muted-foreground">{show.subtitle}</span>
							{/if}
						</span>
					</button>
				</li>
			{/each}
		</ul>
	{/if}
</main>
