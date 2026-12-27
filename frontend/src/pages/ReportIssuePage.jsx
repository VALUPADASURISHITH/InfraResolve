import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { createComplaint, getCategories } from '../api/complaintApi.js';
import { Button } from '../components/Button.jsx';
import { ErrorMessage } from '../components/ErrorMessage.jsx';
import { Input } from '../components/Input.jsx';
import { LoadingSpinner } from '../components/LoadingSpinner.jsx';
import { PageHeader } from '../components/PageHeader.jsx';
import { StatusBadge } from '../components/StatusBadge.jsx';

const MAX_PHOTO_BYTES = 5 * 1024 * 1024;
const ALLOWED_MIME_TYPES = new Set(['image/jpeg', 'image/png']);

export function ReportIssuePage() {
  const navigate = useNavigate();
  const fileInputRef = useRef(null);

  const [categories, setCategories] = useState([]);
  const [loadingCategories, setLoadingCategories] = useState(true);
  const [categoryError, setCategoryError] = useState('');

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [location, setLocation] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [photoFile, setPhotoFile] = useState(null);
  const [previewUrl, setPreviewUrl] = useState('');

  const [fieldErrors, setFieldErrors] = useState({});
  const [submitError, setSubmitError] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [createdComplaint, setCreatedComplaint] = useState(null);

  async function loadCategories() {
    setLoadingCategories(true);
    setCategoryError('');
    try {
      const data = await getCategories();
      setCategories(Array.isArray(data) ? data : []);
    } catch (err) {
      setCategoryError(err.message || 'Unable to load complaint categories.');
    } finally {
      setLoadingCategories(false);
    }
  }

  useEffect(() => {
    let active = true;
    async function fetchCategories() {
      try {
        const data = await getCategories();
        if (active) {
          setCategories(Array.isArray(data) ? data : []);
          setCategoryError('');
        }
      } catch (err) {
        if (active) {
          setCategoryError(err.message || 'Unable to load complaint categories.');
        }
      } finally {
        if (active) {
          setLoadingCategories(false);
        }
      }
    }
    fetchCategories();
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    return () => {
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
      }
    };
  }, [previewUrl]);

  function handleFileChange(event) {
    const file = event.target.files?.[0] || null;
    if (previewUrl) {
      URL.revokeObjectURL(previewUrl);
    }

    if (!file) {
      setPhotoFile(null);
      setPreviewUrl('');
      return;
    }

    const nextErrors = { ...fieldErrors };
    if (!ALLOWED_MIME_TYPES.has(file.type)) {
      nextErrors.photo = 'Only JPEG or PNG images are allowed.';
      setFieldErrors(nextErrors);
      setPhotoFile(null);
      setPreviewUrl('');
      return;
    }
    if (file.size > MAX_PHOTO_BYTES) {
      nextErrors.photo = 'Photo must not exceed 5 MB.';
      setFieldErrors(nextErrors);
      setPhotoFile(null);
      setPreviewUrl('');
      return;
    }

    delete nextErrors.photo;
    setFieldErrors(nextErrors);
    setPhotoFile(file);
    setPreviewUrl(URL.createObjectURL(file));
  }

  function handleRemovePhoto() {
    if (previewUrl) {
      URL.revokeObjectURL(previewUrl);
    }
    setPhotoFile(null);
    setPreviewUrl('');
    if (fileInputRef.current) {
      fileInputRef.current.value = '';
    }
  }

  function validateForm() {
    const errors = {};
    const trimmedTitle = title.trim();
    const trimmedDesc = description.trim();
    const trimmedLoc = location.trim();

    if (!trimmedTitle) {
      errors.title = 'Title is required';
    } else if (trimmedTitle.length > 150) {
      errors.title = 'Title must not exceed 150 characters';
    }

    if (!trimmedDesc) {
      errors.description = 'Description is required';
    } else if (trimmedDesc.length > 2000) {
      errors.description = 'Description must not exceed 2000 characters';
    }

    if (!trimmedLoc) {
      errors.location = 'Location is required';
    } else if (trimmedLoc.length > 255) {
      errors.location = 'Location must not exceed 255 characters';
    }

    if (!categoryId) {
      errors.categoryId = 'Category is required';
    }

    if (!photoFile) {
      errors.photo = 'A before-photo (JPEG or PNG, max 5 MB) is required';
    } else if (!ALLOWED_MIME_TYPES.has(photoFile.type)) {
      errors.photo = 'Only JPEG or PNG images are allowed';
    } else if (photoFile.size > MAX_PHOTO_BYTES) {
      errors.photo = 'Photo must not exceed 5 MB';
    }

    return errors;
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (submitting) {
      return;
    }

    setSubmitError(null);
    const errors = validateForm();
    setFieldErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }

    const formData = new FormData();
    formData.append('title', title.trim());
    formData.append('description', description.trim());
    formData.append('location', location.trim());
    formData.append('categoryId', categoryId);
    formData.append('photo', photoFile);

    setSubmitting(true);
    try {
      const created = await createComplaint(formData);
      handleRemovePhoto();
      setCreatedComplaint(created);
    } catch (err) {
      let friendlyMessage = err.message || 'Unable to submit complaint.';
      if (err.status === 413) {
        friendlyMessage = 'Uploaded file exceeds the maximum allowed size of 5 MB.';
      } else if (err.status === 415) {
        friendlyMessage = 'Unsupported file or request format. Please upload a valid JPEG or PNG image.';
      }
      setSubmitError({
        message: friendlyMessage,
        errors: err.errors || null,
      });
    } finally {
      setSubmitting(false);
    }
  }

  if (createdComplaint) {
    return (
      <div className="stack-lg">
        <PageHeader
          title="Complaint Submitted"
          subtitle="Your infrastructure complaint has been recorded and automatically assigned."
        />
        <section className="card stack-md">
          <div className="row-wrap">
            <StatusBadge status={createdComplaint.status} />
            <strong>Complaint #{createdComplaint.id}</strong>
          </div>
          <p><strong>Title:</strong> {createdComplaint.title}</p>
          <p><strong>Assigned Department:</strong> {createdComplaint.departmentName || 'Pending'}</p>
          <p><strong>Location:</strong> {createdComplaint.location}</p>
          <div className="row-wrap">
            <Link to="/student/my-complaints">
              <Button variant="primary">Go to My Complaints</Button>
            </Link>
            <Link to={`/student/complaints/${createdComplaint.id}`}>
              <Button variant="secondary">View Complaint Details</Button>
            </Link>
          </div>
        </section>
      </div>
    );
  }

  return (
    <div className="stack-lg">
      <PageHeader
        title="Report Issue"
        subtitle="Submit a new infrastructure complaint with location details and a before-photo."
      />

      <section className="card stack-md">
        {loadingCategories && <LoadingSpinner label="Loading categories..." />}

        {!loadingCategories && categoryError && (
          <ErrorMessage
            title="Unable to load categories"
            message={categoryError}
            onRetry={loadCategories}
          />
        )}

        {submitError && (
          <ErrorMessage
            title="Submission failed"
            message={submitError.message}
            errors={submitError.errors}
          />
        )}

        {!loadingCategories && !categoryError && (
          <form className="stack-md" onSubmit={handleSubmit} noValidate>
            <Input
              id="complaint-title"
              name="title"
              label="Complaint Title"
              placeholder="e.g., Ceiling fan not working in Room 301"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              error={fieldErrors.title}
              helperText="Maximum 150 characters."
              required
            />

            <div className="ir-field">
              <label htmlFor="complaint-category" className="ir-label">
                Category <span className="ir-required" aria-hidden="true">*</span>
              </label>
              <select
                id="complaint-category"
                name="categoryId"
                className="ir-select"
                value={categoryId}
                onChange={(e) => setCategoryId(e.target.value)}
                aria-invalid={fieldErrors.categoryId ? 'true' : 'false'}
                required
              >
                <option value="">Select a category</option>
                {categories.map((cat) => (
                  <option key={cat.id} value={cat.id}>
                    {cat.name}
                  </option>
                ))}
              </select>
              {fieldErrors.categoryId && (
                <p className="ir-field-error" role="alert">
                  {fieldErrors.categoryId}
                </p>
              )}
            </div>

            <Input
              id="complaint-location"
              name="location"
              label="Location"
              placeholder="e.g., Academic Block B, Room 301"
              value={location}
              onChange={(e) => setLocation(e.target.value)}
              error={fieldErrors.location}
              helperText="Enter the exact building, floor, or room number (max 255 characters)."
              required
            />

            <div className="ir-field">
              <label htmlFor="complaint-description" className="ir-label">
                Description <span className="ir-required" aria-hidden="true">*</span>
              </label>
              <textarea
                id="complaint-description"
                name="description"
                className={`ir-textarea ${fieldErrors.description ? 'ir-input-error' : ''}`.trim()}
                placeholder="Describe the issue clearly..."
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                aria-invalid={fieldErrors.description ? 'true' : 'false'}
                required
              />
              {fieldErrors.description ? (
                <p className="ir-field-error" role="alert">
                  {fieldErrors.description}
                </p>
              ) : (
                <p className="ir-field-helper">Maximum 2000 characters.</p>
              )}
            </div>

            <div className="ir-field">
              <label htmlFor="complaint-photo" className="ir-label">
                Before-Photo (JPEG or PNG, max 5 MB){' '}
                <span className="ir-required" aria-hidden="true">*</span>
              </label>
              <input
                ref={fileInputRef}
                id="complaint-photo"
                name="photo"
                type="file"
                accept="image/jpeg,image/png"
                onChange={handleFileChange}
              />
              {fieldErrors.photo && (
                <p className="ir-field-error" role="alert">
                  {fieldErrors.photo}
                </p>
              )}
              {previewUrl && (
                <div className="ir-photo-preview-box">
                  <img
                    src={previewUrl}
                    alt="Selected before-photo preview"
                    className="ir-photo-preview-img"
                  />
                  <div className="row-wrap">
                    <Button variant="secondary" size="sm" onClick={handleRemovePhoto}>
                      Remove Selected Image
                    </Button>
                  </div>
                </div>
              )}
            </div>

            <div className="row-wrap">
              <Button type="submit" variant="primary" loading={submitting}>
                Submit Complaint
              </Button>
              <Button
                type="button"
                variant="secondary"
                disabled={submitting}
                onClick={() => navigate('/student/dashboard')}
              >
                Cancel
              </Button>
            </div>
          </form>
        )}
      </section>
    </div>
  );
}
