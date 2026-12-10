<script lang="ts">
	import { playback, setTempoPitch } from '$lib/player.svelte';
	import { t } from '$lib/i18n.svelte';

	let { class: klass = '' }: { class?: string } = $props();

	// Podcast speeds, one tap to advance. Pitch stays wherever the Advanced dialog left it.
	const SPEEDS = [0.75, 1, 1.25, 1.5, 1.75, 2];

	function cycle() {
		const current = SPEEDS.findIndex((s) => Math.abs(s - playback.speed) < 0.01);
		const next = SPEEDS[(current + 1) % SPEEDS.length] ?? 1;
		setTempoPitch(next, playback.semitones);
	}
</script>

<button
	type="button"
	onclick={cycle}
	class={klass}
	aria-label={t('player.speed')}
>
	<span class="tabular-nums">{playback.speed}×</span>
</button>
