const reviewComment = document.getElementById('review-comment');
if (reviewComment) {
    const count = document.querySelector('[data-review-comment-count]');
    reviewComment.addEventListener('input', () => {
        count.textContent = reviewComment.value.length;
    });
}
