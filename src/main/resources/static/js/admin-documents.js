document.addEventListener('DOMContentLoaded', function() {
    const uploadForm = document.getElementById('upload-form');
    const uploadBtn = document.getElementById('upload-btn');
    const uploadStatus = document.getElementById('upload-status');
    const uploadProgress = document.getElementById('upload-progress');
    const deleteModal = document.getElementById('delete-modal');
    const deleteDocName = document.getElementById('delete-doc-name');
    const cancelDeleteBtn = document.getElementById('cancel-delete');
    const confirmDeleteBtn = document.getElementById('confirm-delete');

    let documentToDelete = null;

    // Handle form submission
    if (uploadForm) {
        uploadForm.addEventListener('submit', async function(e) {
            e.preventDefault();

            const fileInput = document.getElementById('file');
            if (!fileInput.files.length) {
                showStatus('Please select a file to upload', 'error');
                return;
            }

            const formData = new FormData(this);

            // Disable button and show progress
            uploadBtn.disabled = true;
            uploadBtn.querySelector('.btn-text').style.display = 'none';
            uploadBtn.querySelector('.btn-loading').style.display = 'inline';
            uploadProgress.style.display = 'block';
            hideStatus();

            try {
                const response = await fetch('/admin/documents/upload', {
                    method: 'POST',
                    body: formData
                });

                const data = await response.json();

                if (response.ok) {
                    showStatus('Document uploaded and processed successfully!', 'success');
                    uploadForm.reset();
                    // Reload page to show new document
                    setTimeout(() => location.reload(), 1500);
                } else {
                    throw new Error(data.message || 'Upload failed');
                }
            } catch (error) {
                showStatus('Upload failed: ' + error.message, 'error');
            } finally {
                uploadBtn.disabled = false;
                uploadBtn.querySelector('.btn-text').style.display = 'inline';
                uploadBtn.querySelector('.btn-loading').style.display = 'none';
                uploadProgress.style.display = 'none';
            }
        });
    }

    // Handle delete buttons
    document.querySelectorAll('.btn-delete').forEach(btn => {
        btn.addEventListener('click', function() {
            documentToDelete = {
                id: this.dataset.id,
                name: this.dataset.name
            };
            deleteDocName.textContent = documentToDelete.name;
            deleteModal.style.display = 'flex';
        });
    });

    // Cancel delete
    if (cancelDeleteBtn) {
        cancelDeleteBtn.addEventListener('click', function() {
            deleteModal.style.display = 'none';
            documentToDelete = null;
        });
    }

    // Confirm delete
    if (confirmDeleteBtn) {
        confirmDeleteBtn.addEventListener('click', async function() {
            if (!documentToDelete) return;

            confirmDeleteBtn.disabled = true;
            confirmDeleteBtn.textContent = 'Deleting...';

            try {
                const response = await fetch(`/admin/documents/api/${documentToDelete.id}`, {
                    method: 'DELETE'
                });

                if (response.ok) {
                    // Remove row from table
                    const row = document.getElementById('doc-' + documentToDelete.id);
                    if (row) {
                        row.remove();
                    }

                    // Check if table is empty
                    const tbody = document.querySelector('.documents-table tbody');
                    if (tbody && tbody.children.length === 0) {
                        location.reload();
                    }

                    deleteModal.style.display = 'none';
                } else {
                    throw new Error('Failed to delete document');
                }
            } catch (error) {
                alert('Failed to delete document: ' + error.message);
            } finally {
                confirmDeleteBtn.disabled = false;
                confirmDeleteBtn.textContent = 'Delete';
                documentToDelete = null;
            }
        });
    }

    // Close modal on outside click
    if (deleteModal) {
        deleteModal.addEventListener('click', function(e) {
            if (e.target === deleteModal) {
                deleteModal.style.display = 'none';
                documentToDelete = null;
            }
        });
    }

    // Helper functions
    function showStatus(message, type) {
        uploadStatus.textContent = message;
        uploadStatus.className = 'status-message ' + type;
    }

    function hideStatus() {
        uploadStatus.className = 'status-message';
        uploadStatus.textContent = '';
    }
});
